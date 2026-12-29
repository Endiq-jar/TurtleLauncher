#include "shader.h"
#include "convert.h"
#include "gl.h"
#include "backend.h"

#define MAX_SHADERS 256
#define MAX_PROGRAMS 128
#define MAX_ATTACHMENTS 8
#define MAX_BINDINGS 8
#define MAX_SHADER_BYTES 262144
#define DEFAULT_SHADER_BUDGET (2048 * 1024)

struct ShaderEntry { unsigned int id, stage, deleted; char *source; size_t length; unsigned int generation; };
struct ProgramEntry { unsigned int id; unsigned int shaders[MAX_ATTACHMENTS]; SentrixBinding bindings[MAX_BINDINGS]; unsigned int binding_count; unsigned int dirty; };
static struct ShaderEntry shaders[MAX_SHADERS];
static struct ProgramEntry programs[MAX_PROGRAMS];
static int state_lock;
static size_t stored_bytes;
static unsigned int generation;

static int ident_char(unsigned char c) { return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_'; }
static int ident_start(unsigned char c) { return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || c == '_'; }
static int whitespace(unsigned char c) { return c == ' ' || c == '\t' || c == '\r' || c == '\n'; }
static int digit(unsigned char c) { return c >= '0' && c <= '9'; }

struct Buffer { char *data; size_t length, capacity; int failed; };
static void append_n(struct Buffer *b, const char *data, size_t n) {
    size_t next;
    char *grown;
    if (b->failed || !n) return;
    if (n > SIZE_MAX - b->length - 1) { b->failed = 1; return; }
    next = b->length + n + 1;
    if (next > b->capacity) {
        size_t capacity = b->capacity ? b->capacity : 1024;
        while (capacity < next) { if (capacity > SIZE_MAX / 2) { b->failed = 1; return; } capacity *= 2; }
        grown = (char *)realloc(b->data, capacity);
        if (!grown) { b->failed = 1; return; }
        b->data = grown; b->capacity = capacity;
    }
    memcpy(b->data + b->length, data, n); b->length += n; b->data[b->length] = '\0';
}
static void append(struct Buffer *b, const char *text) { append_n(b, text, strlen(text)); }
static void append_char(struct Buffer *b, char c) { append_n(b, &c, 1); }
static void append_number(struct Buffer *b, unsigned int value) {
    char number[16]; int n = snprintf(number, sizeof(number), "%u", value);
    if (n > 0 && n < (int)sizeof(number)) append_n(b, number, (size_t)n);
}

static int token_equals(const char *token, size_t n, const char *value) {
    size_t len = strlen(value); return n == len && memcmp(token, value, len) == 0;
}

static const char *legacy_texture(const char *token, size_t n) {
    if (token_equals(token,n,"texture2D") || token_equals(token,n,"texture3D") || token_equals(token,n,"textureCube")) return "texture";
    if (token_equals(token,n,"texture2DProj") || token_equals(token,n,"texture3DProj") || token_equals(token,n,"textureCubeProj")) return "textureProj";
    if (token_equals(token,n,"texture2DLod") || token_equals(token,n,"texture3DLod") || token_equals(token,n,"textureCubeLod") || token_equals(token,n,"texture2DLodEXT") || token_equals(token,n,"textureCubeLodEXT")) return "textureLod";
    if (token_equals(token,n,"texture2DGrad") || token_equals(token,n,"texture2DGradEXT") || token_equals(token,n,"textureCubeGrad") || token_equals(token,n,"textureCubeGradEXT")) return "textureGrad";
    if (token_equals(token,n,"shadow2D") || token_equals(token,n,"shadow2DProj")) return "texture";
    return NULL;
}

static int skip_space(const char *text, size_t *pos, size_t end) {
    size_t p = *pos; while (p < end && whitespace((unsigned char)text[p])) p++; *pos = p; return p < end;
}

static int parse_version(const char *source, size_t *at, size_t *end, int *version, int *es) {
    size_t p = 0, line, q, v = 0; int saw = 0, is_es = 0;
    if (p + 3 <= *end && (unsigned char)source[0] == 0xEF && (unsigned char)source[1] == 0xBB && (unsigned char)source[2] == 0xBF) p = 3;
    while (p < *end) {
        while (p < *end && (source[p] == ' ' || source[p] == '\t' || source[p] == '\r' || source[p] == '\n')) p++;
        if (p + 1 < *end && source[p] == '/' && source[p+1] == '/') { while (p < *end && source[p] != '\n') p++; continue; }
        if (p + 1 < *end && source[p] == '/' && source[p+1] == '*') { p += 2; while (p + 1 < *end && !(source[p]=='*' && source[p+1]=='/')) p++; if (p+1 < *end) p+=2; continue; }
        break;
    }
    if (p >= *end || source[p] != '#') return 0;
    line = p; q = p + 1; while (q < *end && (source[q]==' ' || source[q]=='\t')) q++;
    if (q + 7 > *end || memcmp(source+q,"version",7) != 0) return 0;
    q += 7; while (q < *end && (source[q]==' ' || source[q]=='\t')) q++;
    while (q < *end && digit((unsigned char)source[q])) { if (v > 9999) return 0; v = v*10+(unsigned int)(source[q]-'0'); saw=1; q++; }
    if (!saw) return 0;
    while (q < *end && (source[q]==' ' || source[q]=='\t')) q++;
    if (q + 2 <= *end && memcmp(source+q,"es",2) == 0) is_es = 1;
    while (q < *end && source[q] != '\n') q++;
    if (q < *end) q++;
    *at = line; *end = q; *version = (int)v; *es = is_es; return 1;
}

/* GLES refuses to link stages with different #version numbers, so every
 * translated desktop shader must target the same one: the context's own.
 * Returns 0 when there is no current context. */
static int host_es_version(void) {
    typedef const GLubyte *(*fn_t)(GLenum); fn_t fn=(fn_t)sentrix_backend_host_gl("glGetString");
    const char *text=fn?(const char *)fn(GL_VERSION):NULL; const char *p=text?strstr(text,"OpenGL ES "):NULL; int version;
    if(!p) return 0;
    p+=10; if(!digit((unsigned char)p[0]) || p[1]!='.' || !digit((unsigned char)p[2])) return 0;
    version=(p[0]-'0')*100+(p[2]-'0')*10;
    return version>320?320:version<300?0:version;
}

static int desktop_extension(const char *line, size_t length) {
    return strstr(line,"GL_ARB_") && (size_t)(strstr(line,"GL_ARB_")-line) < length;
}

static int precision_declared(const char *source, size_t length, const char *type) {
    size_t p=0,q,n; const char *word;
    while(p<length) {
        if(source[p]=='/' && p+1<length && source[p+1]=='/') { p+=2; while(p<length && source[p]!='\n') p++; continue; }
        if(source[p]=='/' && p+1<length && source[p+1]=='*') { p+=2; while(p+1<length && !(source[p]=='*' && source[p+1]=='/')) p++; if(p+1<length) p+=2; continue; }
        if(ident_start((unsigned char)source[p])) {
            q=p+1; while(q<length && ident_char((unsigned char)source[q])) q++; n=q-p;
            if(token_equals(source+p,n,"precision")) {
                p=q; while(p<length && whitespace((unsigned char)source[p])) p++;
                q=p; while(q<length && ident_char((unsigned char)source[q])) q++;
                if(token_equals(source+p,q-p,"highp") || token_equals(source+p,q-p,"mediump") || token_equals(source+p,q-p,"lowp")) {
                    p=q; while(p<length && whitespace((unsigned char)source[p])) p++;
                    q=p; while(q<length && ident_char((unsigned char)source[q])) q++;
                    word=type; if(token_equals(source+p,q-p,word)) return 1;
                }
            }
            p=q; continue;
        }
        p++;
    }
    return 0;
}

static int contains_output(const char *source, size_t length, const char *name);

/* GLSL ES has no default precision for most sampler types (and only lowp for
 * sampler2D/samplerCube), so declare highp for every one the shader uses. */
static void append_sampler_precision(struct Buffer *out, const char *source, size_t length) {
    static const char *const types[] = {
        "sampler2D","sampler3D","samplerCube","sampler2DArray","sampler2DShadow","samplerCubeShadow","sampler2DArrayShadow","sampler2DMS","sampler2DMSArray","samplerCubeArray","samplerCubeArrayShadow","samplerBuffer",
        "isampler2D","isampler3D","isamplerCube","isampler2DArray","isampler2DMS","isampler2DMSArray","isamplerCubeArray","isamplerBuffer",
        "usampler2D","usampler3D","usamplerCube","usampler2DArray","usampler2DMS","usampler2DMSArray","usamplerCubeArray","usamplerBuffer"
    };
    size_t i;
    for (i=0;i<sizeof(types)/sizeof(types[0]);i++) {
        if (!contains_output(source,length,types[i]) || precision_declared(source,length,types[i])) continue;
        append(out,"precision highp "); append(out,types[i]); append(out,";\n");
    }
}

static int contains_output(const char *source, size_t length, const char *name) {
    size_t n = strlen(name), i = 0;
    while (i + n <= length) {
        if (memcmp(source+i,name,n)==0 && (i==0 || !ident_char((unsigned char)source[i-1])) && (i+n==length || !ident_char((unsigned char)source[i+n]))) return 1;
        i++;
    }
    return 0;
}

static size_t matching_paren(const char *source, size_t open, size_t length) {
    size_t p=open+1; int depth=1;
    while(p<length) { if(source[p]=='(') depth++; else if(source[p]==')' && --depth==0) return p; p++; }
    return length;
}

static int input_attachment_layout(const char *source,size_t p,size_t length,size_t *end) {
    size_t q=p+6, close, r; while(q<length && whitespace((unsigned char)source[q])) q++;
    if(q>=length || source[q]!='(') return 0;
    close=matching_paren(source,q,length); if(close==length) return 0;
    r=q+1; while(r<close && whitespace((unsigned char)source[r])) r++;
    if(close-r<22 || memcmp(source+r,"input_attachment_index",22)!=0 || (r+22<close && ident_char((unsigned char)source[r+22]))) return 0;
    *end=close+1; return 1;
}

static int subpass_call(struct Buffer *out,const char *source,size_t p,size_t length,size_t *end) {
    size_t open=p,close,comma=length,i,depth=0,first,last,second=0,second_end=0;
    while(open<length && whitespace((unsigned char)source[open])) open++;
    if(open==length || source[open]!='(') return 0;
    close=matching_paren(source,open,length); if(close==length) return 0;
    for(i=open+1;i<close;i++) { if(source[i]=='(') depth++; else if(source[i]==')') depth--; else if(source[i]==',' && depth==0) { comma=i; break; } }
    first=open+1; while(first<(comma<close?comma:close) && whitespace((unsigned char)source[first])) first++;
    last=comma<close?comma:close; while(last>first && whitespace((unsigned char)source[last-1])) last--;
    if(first==last) return 0;
    if(comma<close) { second=comma+1; while(second<close && whitespace((unsigned char)source[second])) second++; second_end=close; while(second_end>second && whitespace((unsigned char)source[second_end-1])) second_end--; if(second==second_end) return 0; }
    append(out,"texelFetch("); append_n(out,source+first,last-first); append(out,", ivec2(gl_FragCoord.xy), ");
    if(comma<close) append_n(out,source+second,second_end-second); else append(out,"0");
    append(out,")"); *end=close+1; return 1;
}

static int buffer_sampler(const char *source,size_t length) {
    return contains_output(source,length,"samplerBuffer") || contains_output(source,length,"isamplerBuffer") || contains_output(source,length,"usamplerBuffer");
}

static int output_declaration(const char *source, size_t start, size_t end, const char *name) {
    size_t p = start, q, n = strlen(name); int has_out = 0;
    while (p < end && source[p] != ';' && source[p] != '{') {
        if (ident_start((unsigned char)source[p])) {
            q=p; while (q<end && ident_char((unsigned char)source[q])) q++;
            if (q-p==3 && memcmp(source+p,"out",3)==0) has_out=1;
            if (has_out && q-p==n && memcmp(source+p,name,n)==0) return 1;
            p=q;
        } else p++;
    }
    return 0;
}

char *sentrix_translate_shader(const char *source, size_t length, const SentrixShaderOptions *options) {
    struct Buffer out = {0};
    size_t at=0, end=length, p=0, i, q, line_start, line_end, n;
    int version=0, es=0, has_version=0, target, generated_frag=0, generated_frag_data[8]={0}, texture_buffer=0;
    unsigned int stage = options ? options->stage : 0;
    if (!source || length > MAX_SHADER_BYTES) return NULL;
    if (length && (unsigned char)source[0]==0xEF && length>=3 && (unsigned char)source[1]==0xBB && (unsigned char)source[2]==0xBF) p=3;
    has_version=parse_version(source,&at,&end,&version,&es);
    texture_buffer=buffer_sampler(source,length);
    target=host_es_version();
    if (!target) target=texture_buffer?320:300;
    if (has_version) {
        if (at>p) append_n(&out,source+p,at-p);
        /* ES sources keep their own version so hand-written pairs still match. */
        if (es && version>=300 && version<=320) target=(texture_buffer && version<310)?target:version;
        p=end;
    }
    append(&out,"#version "); append_number(&out,(unsigned int)target); append(&out," es\n");
    if(texture_buffer) append(&out,"#extension GL_EXT_texture_buffer : enable\n");
    if(!precision_declared(source,length,"float")) append(&out,"precision highp float;\n");
    if(!precision_declared(source,length,"int")) append(&out,"precision highp int;\n");
    append_sampler_precision(&out,source,length);
    if (stage==GL_FRAGMENT_SHADER && contains_output(source,length,"gl_FragColor")) {
        append(&out,"out vec4 sentrix_frag_color;\n"); generated_frag=1;
    }
    if (stage==GL_FRAGMENT_SHADER) {
        for (i=0;i<8;i++) {
            char token[20]; snprintf(token,sizeof(token),"gl_FragData[%u]",(unsigned int)i);
            if (contains_output(source,length,token)) { append(&out,"layout(location = "); append_number(&out,(unsigned int)i); append(&out,") out vec4 sentrix_frag_data_"); append_number(&out,(unsigned int)i); append(&out,";\n"); generated_frag_data[i]=1; }
        }
    }
    while (p<length) {
        if (source[p]=='/' && p+1<length && source[p+1]=='/') { q=p+2; while(q<length && source[q]!='\n') q++; append_n(&out,source+p,q-p); p=q; continue; }
        if (source[p]=='/' && p+1<length && source[p+1]=='*') { q=p+2; while(q+1<length && !(source[q]=='*' && source[q+1]=='/')) q++; if(q+1<length) q+=2; append_n(&out,source+p,q-p); p=q; continue; }
        if (source[p]=='"') { q=p+1; while(q<length) { if(source[q]=='\\' && q+1<length) q+=2; else if(source[q++]=='"') break; } append_n(&out,source+p,q-p); p=q; continue; }
        if (source[p]=='#') {
            line_start=p; line_end=p; while(line_end<length && source[line_end]!='\n') line_end++;
            if (line_end<length) line_end++;
            { size_t directive=p+1; while(directive<line_end && (source[directive]==' ' || source[directive]=='\t')) directive++; if (line_end-directive>=9 && memcmp(source+directive,"extension",9)==0) {
                char *line=sentrix_copy(source+directive,line_end-directive);
                if (line && desktop_extension(line,line_end-directive)) { append(&out,"// Sentrix: removed desktop extension directive\n"); p=line_end; free(line); continue; }
                free(line);
            } }
            append_n(&out,source+line_start,line_end-line_start); p=line_end; continue;
        }
        if (ident_start((unsigned char)source[p])) {
            q=p+1; while(q<length && ident_char((unsigned char)source[q])) q++; n=q-p;
            if (token_equals(source+p,n,"layout") && input_attachment_layout(source,p,length,&q)) { p=q; continue; }
            if (token_equals(source+p,n,"subpassLoad") && subpass_call(&out,source,q,length,&q)) { p=q; continue; }
            if (token_equals(source+p,n,"gl_VertexIndex") && stage==GL_VERTEX_SHADER) append(&out,"gl_VertexID");
            else if (token_equals(source+p,n,"subpassInput") || token_equals(source+p,n,"subpassInputMS")) append(&out,token_equals(source+p,n,"subpassInputMS")?"sampler2DMS":"sampler2D");
            else if (token_equals(source+p,n,"isubpassInput") || token_equals(source+p,n,"isubpassInputMS")) append(&out,token_equals(source+p,n,"isubpassInputMS")?"isampler2DMS":"isampler2D");
            else if (token_equals(source+p,n,"usubpassInput") || token_equals(source+p,n,"usubpassInputMS")) append(&out,token_equals(source+p,n,"usubpassInputMS")?"usampler2DMS":"usampler2D");
            else if (token_equals(source+p,n,"attribute") && stage==GL_VERTEX_SHADER) append(&out,"in");
            else if (token_equals(source+p,n,"varying")) append(&out,stage==GL_VERTEX_SHADER?"out":"in");
            else if (token_equals(source+p,n,"gl_FragColor") && stage==GL_FRAGMENT_SHADER && generated_frag) append(&out,"sentrix_frag_color");
            else if (token_equals(source+p,n,"gl_FragData") && stage==GL_FRAGMENT_SHADER && q<length && source[q]=='[' && q+2<length && digit((unsigned char)source[q+1]) && source[q+2]==']') {
                unsigned int idx=(unsigned int)(source[q+1]-'0'); if(idx<8 && generated_frag_data[idx]) { append(&out,"sentrix_frag_data_"); append_number(&out,idx); q+=3; } else append_n(&out,source+p,n);
            } else if (legacy_texture(source+p,n)) append(&out,legacy_texture(source+p,n));
            else if (token_equals(source+p,n,"out") && stage==GL_FRAGMENT_SHADER && options && options->binding_count) {
                size_t look=q; int found=0; unsigned int location=0;
                for (i=0;i<options->binding_count;i++) if (output_declaration(source,p,length,options->bindings[i].name)) { found=1; location=options->bindings[i].location; break; }
                if (found) { size_t back=p; while(back>0 && (source[back-1]==' '||source[back-1]=='\t')) back--; if(back>0 && source[back-1]==')') { append_n(&out,source+p,n); } else { append(&out,"layout(location = "); append_number(&out,location); append(&out,") out"); } }
                else append_n(&out,source+p,n);
                (void)look;
            } else append_n(&out,source+p,n);
            p=q; continue;
        }
        if (digit((unsigned char)source[p]) || (source[p]=='.' && p+1<length && digit((unsigned char)source[p+1]))) {
            int hex=0, floating=0; size_t token_end; q=p; while(q<length) { unsigned char c=(unsigned char)source[q]; if(ident_char(c) || c=='.' || ((c=='+' || c=='-') && q>p && (source[q-1]=='e' || source[q-1]=='E'))) { if(c=='x' || c=='X') hex=1; if(c=='.' || c=='e' || c=='E') floating=1; q++; } else break; }
            token_end=q; if(!hex && floating && q>p && (source[q-1]=='f' || source[q-1]=='F')) q--;
            append_n(&out,source+p,q-p); p=token_end; continue;
        }
        append_char(&out,source[p++]);
    }
    if (out.failed) { free(out.data); return NULL; }
    if (!out.data) { out.data=(char *)malloc(1); if (out.data) out.data[0]='\0'; }
    if (out.data && !(has_version && es)) { char *typed=sentrix_explicit_conversions(out.data); if(typed) { free(out.data); out.data=typed; } }
    return out.data;
}

static struct ShaderEntry *find_shader(unsigned int id) { size_t i; if(!id) return NULL; for(i=0;i<MAX_SHADERS;i++) if(shaders[i].id==id) return &shaders[i]; return NULL; }
static struct ProgramEntry *find_program(unsigned int id) { size_t i; if(!id) return NULL; for(i=0;i<MAX_PROGRAMS;i++) if(programs[i].id==id) return &programs[i]; return NULL; }
static struct ShaderEntry *new_shader(unsigned int id) {
    size_t i, oldest=0; struct ShaderEntry *entry=find_shader(id); if(entry) return entry;
    for(i=0;i<MAX_SHADERS;i++) if(!shaders[i].id) return &shaders[i];
    for(i=1;i<MAX_SHADERS;i++) if(shaders[i].generation<shaders[oldest].generation) oldest=i;
    entry=&shaders[oldest]; if(entry->source) { stored_bytes-=entry->length; free(entry->source); } memset(entry,0,sizeof(*entry)); return entry;
}
static struct ProgramEntry *new_program(unsigned int id) {
    size_t i; struct ProgramEntry *entry=find_program(id); if(entry) return entry;
    for(i=0;i<MAX_PROGRAMS;i++) if(!programs[i].id) return &programs[i];
    return NULL;
}

void sentrix_shader_init(unsigned int shader, unsigned int stage) {
    struct ShaderEntry *entry; if(!shader) return; sentrix_lock(&state_lock); entry=new_shader(shader); entry->id=shader; entry->stage=stage; entry->generation=++generation; sentrix_unlock(&state_lock);
}
void sentrix_shader_delete(unsigned int shader) {
    struct ShaderEntry *entry; sentrix_lock(&state_lock); entry=find_shader(shader); if(entry) { if(entry->source) { stored_bytes-=entry->length; free(entry->source); } memset(entry,0,sizeof(*entry)); } sentrix_unlock(&state_lock);
}
void sentrix_shader_source(unsigned int shader, const char *source, size_t length) {
    struct ShaderEntry *entry; size_t budget=(size_t)sentrix_config_int("SENTRIX_SHADER_CACHE_KB",2048,0,8192)*1024; char *copy=NULL;
    if(!shader) return;
    sentrix_lock(&state_lock); entry=find_shader(shader); if(!entry) entry=new_shader(shader); entry->id=shader; entry->generation=++generation;
    if(entry->source) { stored_bytes-=entry->length; free(entry->source); entry->source=NULL; entry->length=0; }
    if(source && length<=MAX_SHADER_BYTES && length<=budget && stored_bytes<=budget && length<=budget-stored_bytes) { copy=sentrix_copy(source,length); if(copy) { entry->source=copy; entry->length=length; stored_bytes+=length; } }
    sentrix_unlock(&state_lock);
}
const char *sentrix_shader_original(unsigned int shader, size_t *length) { struct ShaderEntry *entry; const char *value=NULL; sentrix_lock(&state_lock); entry=find_shader(shader); if(entry) { value=entry->source; if(length) *length=entry->length; } sentrix_unlock(&state_lock); return value; }
char *sentrix_shader_original_copy(unsigned int shader, size_t *length) { struct ShaderEntry *entry; char *copy=NULL; sentrix_lock(&state_lock); entry=find_shader(shader); if(entry && entry->source) { copy=sentrix_copy(entry->source,entry->length); if(length) *length=entry->length; } sentrix_unlock(&state_lock); return copy; }
unsigned int sentrix_shader_stage(unsigned int shader) { struct ShaderEntry *entry; unsigned int stage=0; sentrix_lock(&state_lock); entry=find_shader(shader); if(entry) stage=entry->stage; sentrix_unlock(&state_lock); return stage; }
void sentrix_program_create(unsigned int program) { struct ProgramEntry *entry; if(!program) return; sentrix_lock(&state_lock); entry=new_program(program); if(entry) { memset(entry,0,sizeof(*entry)); entry->id=program; } sentrix_unlock(&state_lock); }
void sentrix_program_delete(unsigned int program) { struct ProgramEntry *entry; sentrix_lock(&state_lock); entry=find_program(program); if(entry) memset(entry,0,sizeof(*entry)); sentrix_unlock(&state_lock); }
void sentrix_program_attach(unsigned int program, unsigned int shader) { size_t i; struct ProgramEntry *entry; sentrix_lock(&state_lock); entry=find_program(program); if(!entry) entry=new_program(program); if(entry) { entry->id=program; for(i=0;i<MAX_ATTACHMENTS;i++) if(entry->shaders[i]==shader) break; if(i==MAX_ATTACHMENTS) for(i=0;i<MAX_ATTACHMENTS;i++) if(!entry->shaders[i]) { entry->shaders[i]=shader; break; } entry->dirty=1; } sentrix_unlock(&state_lock); }
void sentrix_program_detach(unsigned int program, unsigned int shader) { size_t i; struct ProgramEntry *entry; sentrix_lock(&state_lock); entry=find_program(program); if(entry) { for(i=0;i<MAX_ATTACHMENTS;i++) if(entry->shaders[i]==shader) entry->shaders[i]=0; entry->dirty=1; } sentrix_unlock(&state_lock); }
void sentrix_program_bind(unsigned int program, unsigned int location, const char *name) {
    size_t i,n; struct ProgramEntry *entry; if(!name) return; n=strlen(name); if(n>=64) return; sentrix_lock(&state_lock); entry=find_program(program); if(!entry) entry=new_program(program); if(entry) { entry->id=program; for(i=0;i<entry->binding_count;i++) if(strcmp(entry->bindings[i].name,name)==0) break; if(i==MAX_BINDINGS) { sentrix_unlock(&state_lock); return; } if(i==entry->binding_count) entry->binding_count++; memcpy(entry->bindings[i].name,name,n+1); entry->bindings[i].location=location; entry->dirty=1; } sentrix_unlock(&state_lock);
}
int sentrix_program_binding(unsigned int program, const char *name) { size_t i; int result=-1; struct ProgramEntry *entry; if(!name) return -1; sentrix_lock(&state_lock); entry=find_program(program); if(entry) for(i=0;i<entry->binding_count;i++) if(strcmp(entry->bindings[i].name,name)==0) { result=(int)entry->bindings[i].location; break; } sentrix_unlock(&state_lock); return result; }

void sentrix_program_link_prepare(unsigned int program) {
    struct ProgramEntry *entry; struct ShaderEntry *shader; size_t i,j; SentrixBinding bindings[MAX_BINDINGS]; unsigned int binding_count=0; unsigned int attached[MAX_ATTACHMENTS]; unsigned int dirty=0;
    sentrix_lock(&state_lock); entry=find_program(program); if(entry) { dirty=entry->dirty; binding_count=entry->binding_count; memcpy(bindings,entry->bindings,sizeof(bindings)); memcpy(attached,entry->shaders,sizeof(attached)); entry->dirty=0; } sentrix_unlock(&state_lock);
    if(sentrix_legacy_mode() || !dirty || !binding_count) return;
    for(i=0;i<MAX_ATTACHMENTS;i++) if(attached[i]) {
        char *copy=NULL; size_t length=0; unsigned int stage=0; char *translated; const char *source; typedef void (*source_fn)(GLuint,GLsizei,const GLchar *const*,const GLint *); typedef void (*compile_fn)(GLuint); source_fn set_source; compile_fn compile_shader;
        sentrix_lock(&state_lock); shader=find_shader(attached[i]); if(shader && shader->source) { copy=sentrix_copy(shader->source,shader->length); length=shader->length; stage=shader->stage; } sentrix_unlock(&state_lock);
        if(!copy || stage!=GL_FRAGMENT_SHADER) { free(copy); continue; }
        for(j=0;j<binding_count;j++) if(contains_output(copy,length,bindings[j].name)) break;
        if(j==binding_count) { free(copy); continue; }
        { SentrixShaderOptions options={stage,bindings,binding_count}; translated=sentrix_translate_shader(copy,length,&options); }
        free(copy); if(!translated) continue; source=translated; set_source=(source_fn)sentrix_backend_gl("glShaderSource"); compile_shader=(compile_fn)sentrix_backend_gl("glCompileShader"); if(set_source) set_source(attached[i],1,&source,NULL); if(compile_shader) compile_shader(attached[i]); free(translated);
    }
}
