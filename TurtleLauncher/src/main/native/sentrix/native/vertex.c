#include "gl.h"
#include "backend.h"

static void attrib_float(GLuint index, GLfloat x, GLfloat y, GLfloat z, GLfloat w) { typedef void (*fn_t)(GLuint,GLfloat,GLfloat,GLfloat,GLfloat); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glVertexAttrib4f",&slot); if(fn) fn(index,x,y,z,w); }
static void attrib_int(GLuint index, GLint x, GLint y, GLint z, GLint w) { typedef void (*fn_t)(GLuint,GLint,GLint,GLint,GLint); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glVertexAttribI4i",&slot); if(fn) fn(index,x,y,z,w); }
static void attrib_uint(GLuint index, GLuint x, GLuint y, GLuint z, GLuint w) { typedef void (*fn_t)(GLuint,GLuint,GLuint,GLuint,GLuint); static void *slot; fn_t fn=(fn_t)sentrix_gl_resolve("glVertexAttribI4ui",&slot); if(fn) fn(index,x,y,z,w); }
static GLfloat norm_signed(int64_t value, int64_t maximum) { return value<0?(GLfloat)value/(GLfloat)(maximum+1):(GLfloat)value/(GLfloat)maximum; }
static GLfloat norm_unsigned(uint64_t value, uint64_t maximum) { return (GLfloat)value/(GLfloat)maximum; }

#define FLOAT_SCALAR(name,type,n) \
SENTRIX_API void name(GLuint index, type x) { attrib_float(index,(GLfloat)x,0,0,1); }
#define FLOAT_SCALAR2(name,type) \
SENTRIX_API void name(GLuint index, type x, type y) { attrib_float(index,(GLfloat)x,(GLfloat)y,0,1); }
#define FLOAT_SCALAR3(name,type) \
SENTRIX_API void name(GLuint index, type x, type y, type z) { attrib_float(index,(GLfloat)x,(GLfloat)y,(GLfloat)z,1); }
#define FLOAT_SCALAR4(name,type) \
SENTRIX_API void name(GLuint index, type x, type y, type z, type w) { attrib_float(index,(GLfloat)x,(GLfloat)y,(GLfloat)z,(GLfloat)w); }
#define FLOAT_VECTOR(name,type,n) \
SENTRIX_API void name(GLuint index, const type *v) { if(!v) return; attrib_float(index,(GLfloat)v[0],n>1?(GLfloat)v[1]:0,n>2?(GLfloat)v[2]:0,n>3?(GLfloat)v[3]:1); }

FLOAT_SCALAR(glVertexAttrib1s,GLshort,1) FLOAT_SCALAR(glVertexAttrib1d,GLdouble,1)
FLOAT_SCALAR2(glVertexAttrib2s,GLshort) FLOAT_SCALAR2(glVertexAttrib2d,GLdouble)
FLOAT_SCALAR3(glVertexAttrib3s,GLshort) FLOAT_SCALAR3(glVertexAttrib3d,GLdouble)
FLOAT_SCALAR4(glVertexAttrib4s,GLshort) FLOAT_SCALAR4(glVertexAttrib4d,GLdouble)
FLOAT_VECTOR(glVertexAttrib1sv,GLshort,1) FLOAT_VECTOR(glVertexAttrib1dv,GLdouble,1)
FLOAT_VECTOR(glVertexAttrib2sv,GLshort,2) FLOAT_VECTOR(glVertexAttrib2dv,GLdouble,2)
FLOAT_VECTOR(glVertexAttrib3sv,GLshort,3) FLOAT_VECTOR(glVertexAttrib3dv,GLdouble,3)
FLOAT_VECTOR(glVertexAttrib4sv,GLshort,4) FLOAT_VECTOR(glVertexAttrib4dv,GLdouble,4)
FLOAT_VECTOR(glVertexAttrib4iv,GLint,4) FLOAT_VECTOR(glVertexAttrib4bv,GLbyte,4) FLOAT_VECTOR(glVertexAttrib4ubv,GLubyte,4) FLOAT_VECTOR(glVertexAttrib4usv,GLushort,4) FLOAT_VECTOR(glVertexAttrib4uiv,GLuint,4)

#define NORM_VECTOR(name,type,max,sign) \
SENTRIX_API void name(GLuint index, const type *v) { if(!v) return; attrib_float(index,sign?(GLfloat)norm_signed(v[0],max):(GLfloat)norm_unsigned(v[0],max),sign?(GLfloat)norm_signed(v[1],max):(GLfloat)norm_unsigned(v[1],max),sign?(GLfloat)norm_signed(v[2],max):(GLfloat)norm_unsigned(v[2],max),sign?(GLfloat)norm_signed(v[3],max):(GLfloat)norm_unsigned(v[3],max)); }
NORM_VECTOR(glVertexAttrib4Nbv,GLbyte,127,1) NORM_VECTOR(glVertexAttrib4Nsv,GLshort,32767,1) NORM_VECTOR(glVertexAttrib4Niv,GLint,2147483647,1)
NORM_VECTOR(glVertexAttrib4Nubv,GLubyte,255,0) NORM_VECTOR(glVertexAttrib4Nusv,GLushort,65535,0) NORM_VECTOR(glVertexAttrib4Nuiv,GLuint,4294967295ull,0)
SENTRIX_API void glVertexAttrib4Nub(GLuint index, GLubyte x, GLubyte y, GLubyte z, GLubyte w) { attrib_float(index,norm_unsigned(x,255),norm_unsigned(y,255),norm_unsigned(z,255),norm_unsigned(w,255)); }

#define INT_SCALAR1(name,type,fn) SENTRIX_API void name(GLuint index,type x) { fn(index,x,0,0,1); }
#define INT_SCALAR2(name,type,fn) SENTRIX_API void name(GLuint index,type x,type y) { fn(index,x,y,0,1); }
#define INT_SCALAR3(name,type,fn) SENTRIX_API void name(GLuint index,type x,type y,type z) { fn(index,x,y,z,1); }
#define INT_VECTOR(name,type,n,fn) SENTRIX_API void name(GLuint index,const type *v) { if(!v) return; fn(index,v[0],n>1?v[1]:0,n>2?v[2]:0,n>3?v[3]:1); }
INT_SCALAR1(glVertexAttribI1i,GLint,attrib_int) INT_SCALAR2(glVertexAttribI2i,GLint,attrib_int) INT_SCALAR3(glVertexAttribI3i,GLint,attrib_int)
INT_SCALAR1(glVertexAttribI1ui,GLuint,attrib_uint) INT_SCALAR2(glVertexAttribI2ui,GLuint,attrib_uint) INT_SCALAR3(glVertexAttribI3ui,GLuint,attrib_uint)
INT_VECTOR(glVertexAttribI1iv,GLint,1,attrib_int) INT_VECTOR(glVertexAttribI2iv,GLint,2,attrib_int) INT_VECTOR(glVertexAttribI3iv,GLint,3,attrib_int)
INT_VECTOR(glVertexAttribI1uiv,GLuint,1,attrib_uint) INT_VECTOR(glVertexAttribI2uiv,GLuint,2,attrib_uint) INT_VECTOR(glVertexAttribI3uiv,GLuint,3,attrib_uint)
SENTRIX_API void glVertexAttribI4bv(GLuint index,const GLbyte *v) { if(v) attrib_int(index,v[0],v[1],v[2],v[3]); }
SENTRIX_API void glVertexAttribI4sv(GLuint index,const GLshort *v) { if(v) attrib_int(index,v[0],v[1],v[2],v[3]); }
SENTRIX_API void glVertexAttribI4ubv(GLuint index,const GLubyte *v) { if(v) attrib_uint(index,v[0],v[1],v[2],v[3]); }
SENTRIX_API void glVertexAttribI4usv(GLuint index,const GLushort *v) { if(v) attrib_uint(index,v[0],v[1],v[2],v[3]); }

static int packed_component(GLuint value, unsigned int shift, unsigned int bits, int is_signed) {
    unsigned int mask=(1u<<bits)-1u, raw=(value>>shift)&mask;
    if(is_signed && (raw&(1u<<(bits-1)))) return (int)raw-(int)(1u<<bits);
    return (int)raw;
}
static GLfloat packed_float(GLuint value, unsigned int shift, unsigned int bits, int is_signed, GLboolean normalized) {
    int raw=packed_component(value,shift,bits,is_signed);
    if(!normalized) return (GLfloat)raw;
    if(is_signed) return raw<0?(GLfloat)raw/(GLfloat)(1u<<(bits-1)):(GLfloat)raw/(GLfloat)((1u<<(bits-1))-1u);
    return (GLfloat)raw/(GLfloat)((1u<<bits)-1u);
}
static void packed_attrib(GLuint index, GLenum type, GLboolean normalized, GLuint value, unsigned int components) {
    int is_signed;
    if(type!=GL_INT_2_10_10_10_REV && type!=GL_UNSIGNED_INT_2_10_10_10_REV) { sentrix_set_gl_error(GL_INVALID_ENUM); return; }
    is_signed=type==GL_INT_2_10_10_10_REV;
    attrib_float(index,packed_float(value,0,10,is_signed,normalized),components>1?packed_float(value,10,10,is_signed,normalized):0,components>2?packed_float(value,20,10,is_signed,normalized):0,components>3?packed_float(value,30,2,is_signed,normalized):1);
}
#define PACKED_SCALAR(name,n) SENTRIX_API void name(GLuint index,GLenum type,GLboolean normalized,GLuint value) { packed_attrib(index,type,normalized,value,n); }
#define PACKED_VECTOR(name,n) SENTRIX_API void name(GLuint index,GLenum type,GLboolean normalized,const GLuint *value) { if(!value) return; packed_attrib(index,type,normalized,*value,n); }
PACKED_SCALAR(glVertexAttribP1ui,1) PACKED_SCALAR(glVertexAttribP2ui,2) PACKED_SCALAR(glVertexAttribP3ui,3) PACKED_SCALAR(glVertexAttribP4ui,4)
PACKED_VECTOR(glVertexAttribP1uiv,1) PACKED_VECTOR(glVertexAttribP2uiv,2) PACKED_VECTOR(glVertexAttribP3uiv,3) PACKED_VECTOR(glVertexAttribP4uiv,4)

void *sentrix_vertex_lookup(const char *name) {
    if(!name) return NULL;
#define MATCH(n) if(strcmp(name,#n)==0) return (void *)n
    MATCH(glVertexAttribP1ui); MATCH(glVertexAttribP2ui); MATCH(glVertexAttribP3ui); MATCH(glVertexAttribP4ui); MATCH(glVertexAttribP1uiv); MATCH(glVertexAttribP2uiv); MATCH(glVertexAttribP3uiv); MATCH(glVertexAttribP4uiv);
    MATCH(glVertexAttrib1s); MATCH(glVertexAttrib1d); MATCH(glVertexAttrib2s); MATCH(glVertexAttrib2d); MATCH(glVertexAttrib3s); MATCH(glVertexAttrib3d); MATCH(glVertexAttrib4s); MATCH(glVertexAttrib4d); MATCH(glVertexAttrib1sv); MATCH(glVertexAttrib1dv); MATCH(glVertexAttrib2sv); MATCH(glVertexAttrib2dv); MATCH(glVertexAttrib3sv); MATCH(glVertexAttrib3dv); MATCH(glVertexAttrib4sv); MATCH(glVertexAttrib4dv); MATCH(glVertexAttrib4iv); MATCH(glVertexAttrib4bv); MATCH(glVertexAttrib4ubv); MATCH(glVertexAttrib4usv); MATCH(glVertexAttrib4uiv); MATCH(glVertexAttrib4Nbv); MATCH(glVertexAttrib4Nsv); MATCH(glVertexAttrib4Niv); MATCH(glVertexAttrib4Nubv); MATCH(glVertexAttrib4Nusv); MATCH(glVertexAttrib4Nuiv); MATCH(glVertexAttrib4Nub); MATCH(glVertexAttribI1i); MATCH(glVertexAttribI2i); MATCH(glVertexAttribI3i); MATCH(glVertexAttribI1ui); MATCH(glVertexAttribI2ui); MATCH(glVertexAttribI3ui); MATCH(glVertexAttribI1iv); MATCH(glVertexAttribI2iv); MATCH(glVertexAttribI3iv); MATCH(glVertexAttribI1uiv); MATCH(glVertexAttribI2uiv); MATCH(glVertexAttribI3uiv); MATCH(glVertexAttribI4bv); MATCH(glVertexAttribI4sv); MATCH(glVertexAttribI4ubv); MATCH(glVertexAttribI4usv);
#undef MATCH
    return NULL;
}
