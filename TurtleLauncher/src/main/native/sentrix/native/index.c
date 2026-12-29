#include "index.h"
#include "backend.h"

#define CACHE_ENTRIES 16
#define MAX_ENTRY_BYTES 131072

struct IndexEntry { void *context; GLuint source, scratch; GLenum type; uintptr_t offset; GLsizei count; GLint base; size_t bytes; unsigned int generation; int valid; };
static struct IndexEntry entries[CACHE_ENTRIES];
static int cache_lock;
static unsigned int generation;
static size_t cache_bytes;

/* Base-vertex entry points are queried on hot draw paths. Cache them once. */
static void *base_slot;
static void *range_base_slot;
static void *inst_base_slot;
static void *base_ext_slot;
static void *range_base_ext_slot;
static void *inst_base_ext_slot;
static void *base_oes_slot;
static void *range_base_oes_slot;
static void *inst_base_oes_slot;

static GLuint get_bound(GLenum pname) { GLint value=0; typedef void (*fn_t)(GLenum,GLint *); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glGetIntegerv",&slot); if(fn) fn(pname,&value); return value>0?(GLuint)value:0; }
static void bind(GLenum target, GLuint buffer) { typedef void (*fn_t)(GLenum,GLuint); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glBindBuffer",&slot); if(fn) fn(target,buffer); }
static void gen(GLsizei n, GLuint *ids) { typedef void (*fn_t)(GLsizei,GLuint *); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glGenBuffers",&slot); if(fn) fn(n,ids); }
static void del(GLsizei n, const GLuint *ids) { typedef void (*fn_t)(GLsizei,const GLuint *); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glDeleteBuffers",&slot); if(fn) fn(n,ids); }
static void data(GLenum target, GLsizeiptr size, const void *ptr, GLenum usage) { typedef void (*fn_t)(GLenum,GLsizeiptr,const void *,GLenum); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glBufferData",&slot); if(fn) fn(target,size,ptr,usage); }
static void *map(GLenum target, GLintptr offset, GLsizeiptr length, GLbitfield access) { typedef void *(*fn_t)(GLenum,GLintptr,GLsizeiptr,GLbitfield); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glMapBufferRange",&slot); return fn?fn(target,offset,length,access):NULL; }
static GLboolean unmap(GLenum target) { typedef GLboolean (*fn_t)(GLenum); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glUnmapBuffer",&slot); return fn?fn(target):GL_FALSE; }
static GLint buffer_size(GLenum target) { GLint size=0; typedef void (*fn_t)(GLenum,GLenum,GLint *); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glGetBufferParameteriv",&slot); if(fn) fn(target,GL_BUFFER_SIZE,&size); return size; }
static void draw(GLenum mode, GLsizei count, GLenum type, const void *indices) { typedef void (*fn_t)(GLenum,GLsizei,GLenum,const void *); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glDrawElements",&slot); if(fn) fn(mode,count,type,indices); }
static void draw_range(GLenum mode, GLuint start, GLuint end, GLsizei count, GLenum type, const void *indices) { typedef void (*fn_t)(GLenum,GLuint,GLuint,GLsizei,GLenum,const void *); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glDrawRangeElements",&slot); if(fn) fn(mode,start,end,count,type,indices); else draw(mode,count,type,indices); }
static void draw_instanced(GLenum mode, GLsizei count, GLenum type, const void *indices, GLsizei instances) { typedef void (*fn_t)(GLenum,GLsizei,GLenum,const void *,GLsizei); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glDrawElementsInstanced",&slot); if(fn) fn(mode,count,type,indices,instances); else for(int i=0;i<instances;i++) draw(mode,count,type,indices); }

static size_t index_size(GLenum type) { switch(type) { case GL_UNSIGNED_BYTE:return 1; case GL_UNSIGNED_SHORT:return 2; case GL_UNSIGNED_INT:return 4; default:return 0; } }
static unsigned int read_index(const unsigned char *data, GLenum type) {
    if(type==GL_UNSIGNED_BYTE) return data[0];
    if(type==GL_UNSIGNED_SHORT) return (unsigned int)data[0] | ((unsigned int)data[1]<<8);
    return (unsigned int)data[0] | ((unsigned int)data[1]<<8) | ((unsigned int)data[2]<<16) | ((unsigned int)data[3]<<24);
}

void sentrix_index_invalidate(unsigned int buffer) {
    size_t i; if(!buffer) return; sentrix_lock(&cache_lock); for(i=0;i<CACHE_ENTRIES;i++) if(entries[i].source==buffer) entries[i].valid=0; sentrix_unlock(&cache_lock);
}
void sentrix_index_invalidate_all(void) { size_t i; sentrix_lock(&cache_lock); for(i=0;i<CACHE_ENTRIES;i++) entries[i].valid=0; sentrix_unlock(&cache_lock); }
void sentrix_index_invalidate_current(void) {
    GLint value=0;
    typedef void (*get_t)(GLenum,GLint *);
    static void *slot;
    get_t get=(get_t)sentrix_gl_resolve("glGetIntegerv",&slot);
    if(get) get(GL_ELEMENT_ARRAY_BUFFER_BINDING,&value);
    if(value>0) sentrix_index_invalidate((GLuint)value);
}

static struct IndexEntry *find_entry(void *context, GLuint source, GLenum type, uintptr_t offset, GLsizei count, GLint base) {
    size_t i; for(i=0;i<CACHE_ENTRIES;i++) if(entries[i].valid && entries[i].context==context && entries[i].source==source && entries[i].type==type && entries[i].offset==offset && entries[i].count==count && entries[i].base==base) { entries[i].generation=++generation; return &entries[i]; } return NULL;
}
static struct IndexEntry *allocate_entry(size_t bytes) {
    size_t i,oldest=0; struct IndexEntry *entry=NULL; size_t budget=(size_t)sentrix_config_int("SENTRIX_INDEX_CACHE_KB",4096,0,16384)*1024;
    if(!budget || bytes>MAX_ENTRY_BYTES || bytes>budget) return NULL;
    for(i=0;i<CACHE_ENTRIES;i++) if(!entries[i].scratch) { entry=&entries[i]; break; }
    if(!entry) { for(i=1;i<CACHE_ENTRIES;i++) if(entries[i].generation<entries[oldest].generation) oldest=i; entry=&entries[oldest]; }
    if(entry->scratch && cache_bytes>=entry->bytes) cache_bytes-=entry->bytes;
    entry->valid=0;
    while(cache_bytes+bytes>budget) {
        size_t evict=0; int found=0;
        for(i=0;i<CACHE_ENTRIES;i++) if(entries[i].scratch && &entries[i]!=entry) { if(!found || entries[i].generation<entries[evict].generation) { evict=i; found=1; } }
        if(!found) break;
        del(1,&entries[evict].scratch); if(cache_bytes>=entries[evict].bytes) cache_bytes-=entries[evict].bytes; memset(&entries[evict],0,sizeof(entries[evict]));
    }
    if(cache_bytes+bytes>budget) return NULL;
    if(!entry->scratch) gen(1,&entry->scratch);
    if(!entry->scratch) return NULL;
    entry->bytes=bytes; entry->generation=++generation; entry->valid=0; cache_bytes+=bytes; return entry;
}

static void draw_emulated_locked(GLenum mode, GLsizei count, GLenum type, const void *indices, GLint base, GLsizei instances, int range, GLuint start, GLuint end) {
    GLuint source=get_bound(GL_ELEMENT_ARRAY_BUFFER_BINDING), scratch=0; uintptr_t offset=(uintptr_t)indices; size_t item=index_size(type), bytes; size_t i; unsigned char *src=NULL; GLuint *out=NULL; int mapped=0; struct IndexEntry *entry=NULL; void *context=sentrix_current_context(); int from_cache=0; GLint source_size=0;
    if(!item || count<=0 || (size_t)count>SIZE_MAX/sizeof(GLuint)) { if(count<0) sentrix_set_gl_error(GL_INVALID_VALUE); return; }
    bytes=(size_t)count*sizeof(GLuint);
    if(source) { source_size=buffer_size(GL_ELEMENT_ARRAY_BUFFER); if(source_size<0 || offset>(size_t)source_size || (size_t)count>(((size_t)source_size-offset)/item)) { sentrix_set_gl_error(GL_INVALID_VALUE); return; } }
    else if(!indices) { sentrix_set_gl_error(GL_INVALID_OPERATION); return; }
    if(source) entry=find_entry(context,source,type,offset,count,base);
    if(entry) { scratch=entry->scratch; from_cache=1; } else if(source) entry=allocate_entry(bytes);
    if(entry) scratch=entry->scratch;
    if(!scratch) { gen(1,&scratch); if(!scratch) { sentrix_set_gl_error(GL_OUT_OF_MEMORY); return; } }
    if(!from_cache) {
        if(source) { src=(unsigned char *)map(GL_ELEMENT_ARRAY_BUFFER,(GLintptr)offset,(GLsizeiptr)((size_t)count*item),GL_MAP_READ_BIT); if(!src) { sentrix_set_gl_error(GL_INVALID_OPERATION); if(!entry) del(1,&scratch); return; } mapped=1; }
        else src=(unsigned char *)indices;
        out=(GLuint *)malloc(bytes); if(!out) { if(mapped) unmap(GL_ELEMENT_ARRAY_BUFFER); if(!entry) del(1,&scratch); sentrix_set_gl_error(GL_OUT_OF_MEMORY); return; }
        for(i=0;i<(size_t)count;i++) { int64_t value=(int64_t)read_index(src+i*item,type)+(int64_t)base; if(value<0 || value>UINT32_MAX) { free(out); if(mapped) unmap(GL_ELEMENT_ARRAY_BUFFER); if(!entry) del(1,&scratch); sentrix_set_gl_error(GL_INVALID_VALUE); return; } out[i]=(GLuint)value; }
        if(mapped) unmap(GL_ELEMENT_ARRAY_BUFFER);
        bind(GL_ELEMENT_ARRAY_BUFFER,scratch); data(GL_ELEMENT_ARRAY_BUFFER,(GLsizeiptr)bytes,out,GL_STATIC_DRAW); bind(GL_ELEMENT_ARRAY_BUFFER,source); free(out);
        if(entry) { entry->context=context; entry->source=source; entry->type=type; entry->offset=offset; entry->count=count; entry->base=base; entry->valid=1; }
    }
    bind(GL_ELEMENT_ARRAY_BUFFER,scratch);
    if(instances>0) draw_instanced(mode,count,GL_UNSIGNED_INT,NULL,instances);
    else if(range) { int64_t lo=(int64_t)start+base,hi=(int64_t)end+base; if(lo<0 || hi<0 || hi>UINT32_MAX) { sentrix_set_gl_error(GL_INVALID_VALUE); bind(GL_ELEMENT_ARRAY_BUFFER,source); if(!entry) del(1,&scratch); return; } draw_range(mode,(GLuint)lo,(GLuint)hi,count,GL_UNSIGNED_INT,NULL); }
    else draw(mode,count,GL_UNSIGNED_INT,NULL);
    bind(GL_ELEMENT_ARRAY_BUFFER,source);
    if(!entry) del(1,&scratch);
}

void sentrix_index_draw(GLenum mode, GLsizei count, GLenum type, const void *indices, GLint base, int instances, int range, GLuint start, GLuint end) {
    typedef void (*base_fn)(GLenum,GLsizei,GLenum,const void *,GLint);
    typedef void (*range_fn)(GLenum,GLuint,GLuint,GLsizei,GLenum,const void *,GLint);
    typedef void (*inst_fn)(GLenum,GLsizei,GLenum,const void *,GLsizei,GLint);
    base_fn native_base; range_fn native_range; inst_fn native_inst;
    if(count<0) { sentrix_set_gl_error(GL_INVALID_VALUE); return; } if(!count) return;
    if(!index_size(type)) { sentrix_set_gl_error(GL_INVALID_ENUM); return; }
    if(!base) { if(instances>0) draw_instanced(mode,count,type,indices,instances); else if(range) draw_range(mode,start,end,count,type,indices); else draw(mode,count,type,indices); return; }
    if(instances>0) {
        native_inst=(inst_fn)sentrix_gl_resolve("glDrawElementsInstancedBaseVertex",&inst_base_slot);
        if(!native_inst) native_inst=(inst_fn)sentrix_gl_resolve("glDrawElementsInstancedBaseVertexEXT",&inst_base_ext_slot);
        if(!native_inst) native_inst=(inst_fn)sentrix_gl_resolve("glDrawElementsInstancedBaseVertexOES",&inst_base_oes_slot);
        if(native_inst) { native_inst(mode,count,type,indices,instances,base); return; }
    } else if(range) {
        native_range=(range_fn)sentrix_gl_resolve("glDrawRangeElementsBaseVertex",&range_base_slot);
        if(!native_range) native_range=(range_fn)sentrix_gl_resolve("glDrawRangeElementsBaseVertexEXT",&range_base_ext_slot);
        if(!native_range) native_range=(range_fn)sentrix_gl_resolve("glDrawRangeElementsBaseVertexOES",&range_base_oes_slot);
        if(native_range) { native_range(mode,start,end,count,type,indices,base); return; }
    } else {
        native_base=(base_fn)sentrix_gl_resolve("glDrawElementsBaseVertex",&base_slot);
        if(!native_base) native_base=(base_fn)sentrix_gl_resolve("glDrawElementsBaseVertexEXT",&base_ext_slot);
        if(!native_base) native_base=(base_fn)sentrix_gl_resolve("glDrawElementsBaseVertexOES",&base_oes_slot);
        if(native_base) { native_base(mode,count,type,indices,base); return; }
    }
    sentrix_lock(&cache_lock);
    draw_emulated_locked(mode,count,type,indices,base,instances,range,start,end);
    sentrix_unlock(&cache_lock);
}

void sentrix_index_multi(GLenum mode, const GLsizei *counts, GLenum type, const void *const *indices, GLsizei drawcount, const GLint *bases) {
    typedef void (*multi_fn)(GLenum,const GLsizei *,GLenum,const void *const *,GLsizei,const GLint *); multi_fn native;
    GLsizei i; if(!drawcount) return; if(drawcount<0 || !counts || !indices || !bases) { sentrix_set_gl_error(GL_INVALID_VALUE); return; }
    native=(multi_fn)sentrix_backend_gl("glMultiDrawElementsBaseVertex"); if(!native) native=(multi_fn)sentrix_backend_gl("glMultiDrawElementsBaseVertexEXT"); if(!native) native=(multi_fn)sentrix_backend_gl("glMultiDrawElementsBaseVertexOES"); if(native) { native(mode,counts,type,indices,drawcount,bases); return; }
    for(i=0;i<drawcount;i++) sentrix_index_draw(mode,counts[i],type,indices[i],bases[i],0,0,0,0);
}
