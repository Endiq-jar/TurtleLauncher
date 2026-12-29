#include "gl_special.h"
#include "backend.h"
#include "shader.h"
#include "index.h"

static const char *extensions[] = {
    "GL_ARB_framebuffer_object", "GL_ARB_vertex_array_object", "GL_ARB_instanced_arrays",
    "GL_ARB_draw_elements_base_vertex", "GL_ARB_texture_non_power_of_two", "GL_ARB_texture_rg",
    "GL_ARB_texture_float", "GL_ARB_half_float_vertex", "GL_ARB_uniform_buffer_object",
    "GL_ARB_sampler_objects", "GL_ARB_sync", "GL_ARB_vertex_buffer_object",
    "GL_ARB_pixel_buffer_object", "GL_ARB_shader_objects", "GL_ARB_vertex_shader",
    "GL_ARB_fragment_shader", "GL_ARB_shading_language_100", "GL_ARB_texture_storage",
    "GL_ARB_explicit_attrib_location", "GL_ARB_shader_bit_encoding", "GL_ARB_timer_query",
    "GL_ARB_texture_buffer_object", "GL_ARB_buffer_storage"
};
static char extension_string[1024];
/* Persistent mapping lets Minecraft stream vertex data without stalling every
 * frame. Offered only where the driver has it and base-vertex draws are native
 * (the index emulation cannot read immutable buffers). */
static int buffer_storage_supported(void) {
    typedef const GLubyte *(*string_t)(GLenum); string_t get; const char *list,*version,*setting=getenv("SENTRIX_BUFFER_STORAGE");
    if(setting && strcmp(setting,"0")==0) return 0;
    get=(string_t)sentrix_backend_host_gl("glGetString"); if(!get) return 0;
    version=(const char *)get(GL_VERSION); list=(const char *)get(GL_EXTENSIONS);
    return version && strstr(version,"OpenGL ES 3.2") && list && strstr(list,"GL_EXT_buffer_storage") && sentrix_backend_host_gl("glBufferStorageEXT");
}
static int extension_available(const char *name) {
    if(strcmp(name,"GL_ARB_texture_buffer_object")==0) return sentrix_backend_host_gl("glTexBuffer") || sentrix_backend_host_gl("glTexBufferEXT") || sentrix_backend_host_gl("glTexBufferOES");
    if(strcmp(name,"GL_ARB_buffer_storage")==0) return buffer_storage_supported();
    return 1;
}
static const char *extension_at(size_t index) {
    size_t i; for(i=0;i<sizeof(extensions)/sizeof(extensions[0]);i++) if(extension_available(extensions[i]) && index--==0) return extensions[i];
    return NULL;
}
static size_t extension_count(void) { size_t count=0; while(extension_at(count)) count++; return count; }
static const char *extension_list(void) {
    size_t i,pos=0; const char *name;
    for(i=0;(name=extension_at(i));i++) { size_t n=strlen(name); if(pos+n+2>=sizeof(extension_string)) break; if(pos) extension_string[pos++]=' '; memcpy(extension_string+pos,name,n); pos+=n; }
    extension_string[pos]='\0'; return extension_string;
}

SENTRIX_API void glBufferStorage(GLenum target, GLsizeiptr size, const void *data, GLbitfield flags) {
    typedef void (*fn_t)(GLenum,GLsizeiptr,const void *,GLbitfield); static void *slot;
    fn_t fn=(fn_t)sentrix_gl_resolve(sentrix_legacy_mode()?"glBufferStorage":"glBufferStorageEXT",&slot);
    if(fn) fn(target,size,data,flags); else sentrix_set_gl_error(GL_INVALID_OPERATION);
}

/* GL_FRAMEBUFFER_SRGB is off by default on desktop GL but on by default in
 * GLES. Match desktop, else colours get gamma-encoded twice (faded screen).
 * Uses GL_EXT_sRGB_write_control; does nothing on drivers without it. */
void sentrix_disable_srgb_encode(void) {
    typedef const GLubyte *(*string_t)(GLenum); typedef void (*disable_t)(GLenum); string_t get; disable_t disable; const char *list;
    if(sentrix_legacy_mode()) return;
    get=(string_t)sentrix_backend_host_gl("glGetString"); disable=(disable_t)sentrix_backend_host_gl("glDisable");
    list=get?(const char *)get(GL_EXTENSIONS):NULL;
    if(disable && list && strstr(list,"GL_EXT_sRGB_write_control")) disable(0x8DB9 /* GL_FRAMEBUFFER_SRGB */);
}

SENTRIX_API const GLubyte *glGetString(GLenum name) {
    typedef const GLubyte *(*fn_t)(GLenum); static void *slot; fn_t fn; int legacy=sentrix_legacy_mode();
    if(name==GL_VERSION) sentrix_disable_srgb_encode(); /* also covers contexts not made current through Sentrix EGL */
    switch(name) {
        case GL_VENDOR: return (const GLubyte *)"Sentrix";
        case GL_RENDERER: return (const GLubyte *)(legacy?"Sentrix Renderer (GL4ES legacy compatibility)":"Sentrix Renderer (OpenGL ES 3.x)");
        case GL_VERSION: return (const GLubyte *)(legacy?"2.1 Sentrix Renderer " SENTRIX_VERSION:"3.3.0 Sentrix Renderer " SENTRIX_VERSION);
        case GL_SHADING_LANGUAGE_VERSION: return (const GLubyte *)(legacy?"1.20 Sentrix (GL4ES)":"3.30 Sentrix (GLSL ES 3.00/3.20)");
        case GL_EXTENSIONS: if(!legacy) return (const GLubyte *)extension_list(); break;
        default: break;
    }
    fn=(fn_t)sentrix_gl_resolve("glGetString",&slot); return fn?fn(name):NULL;
}
SENTRIX_API const GLubyte *glGetStringi(GLenum name, GLuint index) { typedef const GLubyte *(*fn_t)(GLenum,GLuint); static void *slot; fn_t fn; if(name==GL_EXTENSIONS && !sentrix_legacy_mode()) return (const GLubyte *)extension_at(index); fn=(fn_t)sentrix_gl_resolve("glGetStringi",&slot); return fn?fn(name,index):NULL; }
SENTRIX_API void glGetIntegerv(GLenum name, GLint *data) {
    typedef void (*fn_t)(GLenum,GLint *); static void *slot; fn_t fn; int legacy=sentrix_legacy_mode();
    if(!data) return;
    switch(name) {
        case GL_MAJOR_VERSION: *data=legacy?2:3; return;
        case GL_MINOR_VERSION: *data=legacy?1:3; return;
        case GL_NUM_EXTENSIONS: if(!legacy) { *data=(GLint)extension_count(); return; } break;
        case GL_CONTEXT_PROFILE_MASK: *data=legacy?GL_CONTEXT_COMPATIBILITY_PROFILE_BIT:GL_CONTEXT_CORE_PROFILE_BIT; return;
        case GL_CONTEXT_FLAGS: *data=legacy?0:GL_CONTEXT_FLAG_FORWARD_COMPATIBLE_BIT; return;
        default: break;
    }
    fn=(fn_t)sentrix_gl_resolve("glGetIntegerv",&slot); if(fn) fn(name,data);
}
SENTRIX_API GLenum glGetError(void) { GLenum own=sentrix_take_gl_error(); typedef GLenum (*fn_t)(void); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glGetError",&slot); if(own) return own; return fn?fn():GL_NO_ERROR; }

SENTRIX_API GLuint glCreateShader(GLenum stage) { typedef GLuint (*fn_t)(GLenum); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glCreateShader",&slot); GLuint shader=fn?fn(stage):0; if(shader) sentrix_shader_init(shader,stage); return shader; }
SENTRIX_API void glDeleteShader(GLuint shader) { typedef void (*fn_t)(GLuint); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glDeleteShader",&slot); if(fn) fn(shader); sentrix_shader_delete(shader); }
SENTRIX_API void glShaderSource(GLuint shader, GLsizei count, const GLchar *const *strings, const GLint *lengths) {
    typedef void (*fn_t)(GLuint,GLsizei,const GLchar *const *,const GLint *); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glShaderSource",&slot); char *joined=NULL,*translated=NULL; const char *source; size_t total=0,i,n; unsigned int stage;
    if(!fn) return;
    if(count<0 || (count && !strings)) { sentrix_set_gl_error(GL_INVALID_VALUE); return; }
    for(i=0;i<(size_t)count;i++) { if(!strings[i]) continue; n=lengths && lengths[i]>=0?(size_t)lengths[i]:strlen(strings[i]); if(n>SIZE_MAX-total-1 || total+n>262144) { fn(shader,count,strings,lengths); return; } total+=n; }
    if(total) { joined=(char *)malloc(total+1); if(!joined) { sentrix_set_gl_error(GL_OUT_OF_MEMORY); return; } total=0; for(i=0;i<(size_t)count;i++) if(strings[i]) { n=lengths && lengths[i]>=0?(size_t)lengths[i]:strlen(strings[i]); memcpy(joined+total,strings[i],n); total+=n; } joined[total]='\0'; }
    stage=sentrix_shader_stage(shader); if(!stage) { typedef void (*get_fn)(GLuint,GLenum,GLint *); get_fn get=(get_fn)sentrix_backend_gl("glGetShaderiv"); GLint value=0; if(get) get(shader,GL_SHADER_TYPE,&value); stage=(unsigned int)value; }
    if(joined) { SentrixShaderOptions options={stage,NULL,0}; translated=sentrix_legacy_mode()?NULL:sentrix_translate_shader(joined,total,&options); if(translated) { source=translated; fn(shader,1,&source,NULL); sentrix_shader_source(shader,joined,total); free(translated); } else { fn(shader,count,strings,lengths); sentrix_shader_source(shader,joined,total); } free(joined); }
    else { fn(shader,count,strings,lengths); sentrix_shader_source(shader,NULL,0); }
}
SENTRIX_API void glGetShaderSource(GLuint shader, GLsizei buf_size, GLsizei *length, GLchar *source) {
    typedef void (*fn_t)(GLuint,GLsizei,GLsizei *,GLchar *); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glGetShaderSource",&slot); size_t original_length=0; char *original=sentrix_shader_original_copy(shader,&original_length); size_t copy;
    if(!original) { if(fn) fn(shader,buf_size,length,source); return; }
    if(buf_size<0) { free(original); sentrix_set_gl_error(GL_INVALID_VALUE); return; }
    copy=buf_size>0 && original_length>(size_t)buf_size-1?(size_t)buf_size-1:original_length;
    if(buf_size==0) copy=0;
    if(source && buf_size>0) { memcpy(source,original,copy); source[copy]='\0'; }
    if(length) *length=(GLsizei)copy;
    free(original);
}
SENTRIX_API GLuint glCreateProgram(void) { typedef GLuint (*fn_t)(void); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glCreateProgram",&slot); GLuint program=fn?fn():0; if(program) sentrix_program_create(program); return program; }
SENTRIX_API void glDeleteProgram(GLuint program) { typedef void (*fn_t)(GLuint); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glDeleteProgram",&slot); if(fn) fn(program); sentrix_program_delete(program); }
SENTRIX_API void glAttachShader(GLuint program, GLuint shader) { typedef void (*fn_t)(GLuint,GLuint); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glAttachShader",&slot); if(fn) fn(program,shader); sentrix_program_attach(program,shader); }
SENTRIX_API void glDetachShader(GLuint program, GLuint shader) { typedef void (*fn_t)(GLuint,GLuint); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glDetachShader",&slot); if(fn) fn(program,shader); sentrix_program_detach(program,shader); }
SENTRIX_API void glLinkProgram(GLuint program) { typedef void (*fn_t)(GLuint); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glLinkProgram",&slot); sentrix_program_link_prepare(program); if(fn) fn(program); }
SENTRIX_API void glBindFragDataLocation(GLuint program, GLuint color, const GLchar *name) { typedef void (*fn_t)(GLuint,GLuint,const GLchar *); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glBindFragDataLocation",&slot); if(fn) fn(program,color,name); else { fn=(fn_t)sentrix_backend_gl("glBindFragDataLocationEXT"); if(fn) fn(program,color,name); } sentrix_program_bind(program,color,name); }
SENTRIX_API GLint glGetFragDataLocation(GLuint program, const GLchar *name) { typedef GLint (*fn_t)(GLuint,const GLchar *); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glGetFragDataLocation",&slot); int stored=sentrix_program_binding(program,name); if(stored>=0) return stored; if(fn) return fn(program,name); fn=(fn_t)sentrix_backend_gl("glGetFragDataLocationEXT"); if(fn) return fn(program,name); return -1; }

/* Desktop GL accepts these depth formats with FLOAT data; GLES only accepts
 * DEPTH_COMPONENT32F. Minecraft creates its depth buffers this way. */
SENTRIX_API void glTexImage2D(GLenum target, GLint level, GLint internalformat, GLsizei width, GLsizei height, GLint border, GLenum format, GLenum type, const void *pixels) {
    typedef void (*fn_t)(GLenum,GLint,GLint,GLsizei,GLsizei,GLint,GLenum,GLenum,const void *); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glTexImage2D",&slot);
    if(!sentrix_legacy_mode() && format==0x1902 /* GL_DEPTH_COMPONENT */) {
        if(type==0x1406 /* GL_FLOAT */) internalformat=0x8CAC; /* GL_DEPTH_COMPONENT32F */
        else if(internalformat==0x81A7 /* GL_DEPTH_COMPONENT32 */) internalformat=0x81A6; /* GL_DEPTH_COMPONENT24 */
    }
    if(fn) fn(target,level,internalformat,width,height,border,format,type,pixels);
}

SENTRIX_API void glBindTexture(GLenum target, GLuint texture) { typedef void (*fn_t)(GLenum,GLuint); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glBindTexture",&slot); if(target==GL_TEXTURE_1D) target=GL_TEXTURE_2D; if(fn) fn(target,texture); }
SENTRIX_API void glBufferData(GLenum target, GLsizeiptr size, const void *data, GLenum usage) { typedef void (*fn_t)(GLenum,GLsizeiptr,const void *,GLenum); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glBufferData",&slot); if(fn) fn(target,size,data,usage); if(target==GL_ELEMENT_ARRAY_BUFFER) sentrix_index_invalidate_current(); }
SENTRIX_API void glBufferSubData(GLenum target, GLintptr offset, GLsizeiptr size, const void *data) { typedef void (*fn_t)(GLenum,GLintptr,GLsizeiptr,const void *); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glBufferSubData",&slot); if(fn) fn(target,offset,size,data); if(target==GL_ELEMENT_ARRAY_BUFFER) sentrix_index_invalidate_current(); }
SENTRIX_API void glCopyBufferSubData(GLenum read_target, GLenum write_target, GLintptr read_offset, GLintptr write_offset, GLsizeiptr size) { typedef void (*fn_t)(GLenum,GLenum,GLintptr,GLintptr,GLsizeiptr); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glCopyBufferSubData",&slot); if(fn) fn(read_target,write_target,read_offset,write_offset,size); if(write_target==GL_ELEMENT_ARRAY_BUFFER || write_target==GL_COPY_WRITE_BUFFER) sentrix_index_invalidate_all(); }
SENTRIX_API void glDeleteBuffers(GLsizei n, const GLuint *buffers) { typedef void (*fn_t)(GLsizei,const GLuint *); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glDeleteBuffers",&slot); GLsizei i; if(fn) fn(n,buffers); if(buffers) for(i=0;i<n;i++) sentrix_index_invalidate(buffers[i]); }
SENTRIX_API void *glMapBufferRange(GLenum target, GLintptr offset, GLsizeiptr length, GLbitfield access) { typedef void *(*fn_t)(GLenum,GLintptr,GLsizeiptr,GLbitfield); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glMapBufferRange",&slot); return fn?fn(target,offset,length,access):NULL; }
SENTRIX_API GLboolean glUnmapBuffer(GLenum target) { typedef GLboolean (*fn_t)(GLenum); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glUnmapBuffer",&slot); GLboolean result=fn?fn(target):GL_FALSE; if(target==GL_ELEMENT_ARRAY_BUFFER) sentrix_index_invalidate_current(); return result; }

SENTRIX_API void glDrawElementsBaseVertex(GLenum mode, GLsizei count, GLenum type, const void *indices, GLint base) { sentrix_index_draw(mode,count,type,indices,base,0,0,0,0); }
SENTRIX_API void glDrawRangeElementsBaseVertex(GLenum mode, GLuint start, GLuint end, GLsizei count, GLenum type, const void *indices, GLint base) { sentrix_index_draw(mode,count,type,indices,base,0,1,start,end); }
SENTRIX_API void glDrawElementsInstancedBaseVertex(GLenum mode, GLsizei count, GLenum type, const void *indices, GLsizei instances, GLint base) { if(instances<0) { sentrix_set_gl_error(GL_INVALID_VALUE); return; } sentrix_index_draw(mode,count,type,indices,base,instances,0,0,0); }
SENTRIX_API void glMultiDrawElementsBaseVertex(GLenum mode, const GLsizei *count, GLenum type, const void *const *indices, GLsizei drawcount, const GLint *base) { sentrix_index_multi(mode,count,type,indices,drawcount,base); }
SENTRIX_API void glMultiDrawArrays(GLenum mode, const GLint *first, const GLsizei *count, GLsizei drawcount) { typedef void (*fn_t)(GLenum,const GLint *,const GLsizei *,GLsizei); typedef void (*draw_t)(GLenum,GLint,GLsizei); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glMultiDrawArraysEXT",&slot); draw_t one; GLsizei i; if(!drawcount) return; if(drawcount<0 || !first || !count) { sentrix_set_gl_error(GL_INVALID_VALUE); return; } if(fn) { fn(mode,first,count,drawcount); return; } one=(draw_t)sentrix_backend_gl("glDrawArrays"); if(one) for(i=0;i<drawcount;i++) one(mode,first[i],count[i]); }
SENTRIX_API void glMultiDrawElements(GLenum mode, const GLsizei *count, GLenum type, const void *const *indices, GLsizei drawcount) { typedef void (*fn_t)(GLenum,const GLsizei *,GLenum,const void *const *,GLsizei); typedef void (*draw_t)(GLenum,GLsizei,GLenum,const void *); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glMultiDrawElementsEXT",&slot); draw_t one; GLsizei i; if(!drawcount) return; if(drawcount<0 || !count || !indices) { sentrix_set_gl_error(GL_INVALID_VALUE); return; } if(fn) { fn(mode,count,type,indices,drawcount); return; } one=(draw_t)sentrix_backend_gl("glDrawElements"); if(one) for(i=0;i<drawcount;i++) one(mode,count[i],type,indices[i]); }

SENTRIX_API void glGetBufferParameteri64v(GLenum target, GLenum pname, GLint64 *data) { typedef void (*fn_t)(GLenum,GLenum,GLint64 *); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glGetBufferParameteri64v",&slot); if(!data) return; if(fn) fn(target,pname,data); else { typedef void (*small_t)(GLenum,GLenum,GLint *); small_t small=(small_t)sentrix_backend_gl("glGetBufferParameteriv"); GLint value=0; if(small) small(target,pname,&value); *data=value; } }
SENTRIX_API void glSampleMaski(GLuint mask, GLbitfield value) { typedef void (*fn_t)(GLuint,GLbitfield); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glSampleMaski",&slot); if(fn) fn(mask,value); else if(mask!=0) sentrix_set_gl_error(GL_INVALID_VALUE); }
SENTRIX_API void glGetMultisamplefv(GLenum pname, GLuint index, GLfloat *value) { typedef void (*fn_t)(GLenum,GLuint,GLfloat *); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glGetMultisamplefv",&slot); if(!value) return; if(fn) { fn(pname,index,value); return; } if(pname!=GL_SAMPLE_POSITION) { sentrix_set_gl_error(GL_INVALID_ENUM); return; } if(index>0) { sentrix_set_gl_error(GL_INVALID_VALUE); return; } value[0]=0.5f; value[1]=0.5f; }
SENTRIX_API void glFramebufferTexture(GLenum target, GLenum attachment, GLuint texture, GLint level) { typedef void (*fn_t)(GLenum,GLenum,GLuint,GLint); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glFramebufferTexture",&slot); if(fn) fn(target,attachment,texture,level); else { typedef void (*tex_t)(GLenum,GLenum,GLenum,GLuint,GLint); tex_t tex=(tex_t)sentrix_backend_gl("glFramebufferTexture2D"); if(tex) tex(target,attachment,GL_TEXTURE_2D,texture,level); } }

SENTRIX_API void glTexImage2DMultisample(GLenum target, GLsizei samples, GLenum internalformat, GLsizei width, GLsizei height, GLboolean fixed) { typedef void (*fn_t)(GLenum,GLsizei,GLenum,GLsizei,GLsizei,GLboolean); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glTexImage2DMultisample",&slot); if(fn) fn(target,samples,internalformat,width,height,fixed); else { typedef void (*storage_t)(GLenum,GLsizei,GLenum,GLsizei,GLsizei); storage_t storage=(storage_t)sentrix_backend_gl("glTexStorage2D"); if(storage) storage(GL_TEXTURE_2D,1,internalformat,width,height); else sentrix_set_gl_error(GL_INVALID_OPERATION); } }
SENTRIX_API void glTexImage3DMultisample(GLenum target, GLsizei samples, GLenum internalformat, GLsizei width, GLsizei height, GLsizei depth, GLboolean fixed) { typedef void (*fn_t)(GLenum,GLsizei,GLenum,GLsizei,GLsizei,GLsizei,GLboolean); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glTexImage3DMultisample",&slot); if(fn) fn(target,samples,internalformat,width,height,depth,fixed); else { typedef void (*storage_t)(GLenum,GLsizei,GLenum,GLsizei,GLsizei,GLsizei); storage_t storage=(storage_t)sentrix_backend_gl("glTexStorage3D"); if(storage) storage(GL_TEXTURE_3D,1,internalformat,width,height,depth); else sentrix_set_gl_error(GL_INVALID_OPERATION); } }
SENTRIX_API void glPrimitiveRestartIndex(GLuint index) { if(index==0xFFFFFFFFu) { typedef void (*fn_t)(GLenum); fn_t fn=(fn_t)sentrix_backend_gl("glEnable"); if(fn) fn(GL_PRIMITIVE_RESTART_FIXED_INDEX); } else sentrix_set_gl_error(GL_INVALID_OPERATION); }
SENTRIX_API void glProvokingVertex(GLenum mode) { if(mode!=GL_LAST_VERTEX_CONVENTION) sentrix_set_gl_error(GL_INVALID_OPERATION); }

SENTRIX_API void glEnable(GLenum cap) { typedef void (*fn_t)(GLenum); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glEnable",&slot); if(sentrix_legacy_mode()) { if(fn) fn(cap); return; } if(cap==GL_TEXTURE_2D || cap==GL_ALPHA_TEST || cap==GL_LIGHTING || cap==GL_FOG || cap==GL_COLOR_MATERIAL || cap==GL_NORMALIZE || cap==GL_RESCALE_NORMAL || cap==GL_POINT_SPRITE || cap==GL_VERTEX_PROGRAM_POINT_SIZE || cap==GL_TEXTURE_GEN_S || cap==GL_TEXTURE_GEN_T || cap==GL_TEXTURE_GEN_R || cap==GL_TEXTURE_GEN_Q) return; if(fn) fn(cap); }
SENTRIX_API void glDisable(GLenum cap) { typedef void (*fn_t)(GLenum); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glDisable",&slot); if(sentrix_legacy_mode()) { if(fn) fn(cap); return; } if(cap==GL_TEXTURE_2D || cap==GL_ALPHA_TEST || cap==GL_LIGHTING || cap==GL_FOG || cap==GL_COLOR_MATERIAL || cap==GL_NORMALIZE || cap==GL_RESCALE_NORMAL || cap==GL_POINT_SPRITE || cap==GL_VERTEX_PROGRAM_POINT_SIZE || cap==GL_TEXTURE_GEN_S || cap==GL_TEXTURE_GEN_T || cap==GL_TEXTURE_GEN_R || cap==GL_TEXTURE_GEN_Q) return; if(fn) fn(cap); }
SENTRIX_API GLboolean glIsEnabled(GLenum cap) { typedef GLboolean (*fn_t)(GLenum); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glIsEnabled",&slot); if(sentrix_legacy_mode()) return fn?fn(cap):GL_FALSE; if(cap==GL_TEXTURE_2D) return GL_TRUE; if(cap==GL_ALPHA_TEST || cap==GL_LIGHTING || cap==GL_FOG || cap==GL_COLOR_MATERIAL || cap==GL_NORMALIZE || cap==GL_RESCALE_NORMAL || cap==GL_POINT_SPRITE || cap==GL_VERTEX_PROGRAM_POINT_SIZE || cap==GL_TEXTURE_GEN_S || cap==GL_TEXTURE_GEN_T || cap==GL_TEXTURE_GEN_R || cap==GL_TEXTURE_GEN_Q) return GL_FALSE; return fn?fn(cap):GL_FALSE; }

SENTRIX_API void glBindFragDataLocationIndexed(GLuint program, GLuint color, GLuint index, const GLchar *name) { if(index!=0) { sentrix_set_gl_error(GL_INVALID_VALUE); return; } glBindFragDataLocation(program,color,name); }
SENTRIX_API GLint glGetFragDataIndex(GLuint program, const GLchar *name) { (void)program; (void)name; return 0; }
