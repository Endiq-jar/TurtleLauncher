#include "backend.h"
#include "gl_special.h"

void *sentrix_lookup(const char *name) {
    void *result;
    if(!name) return NULL;
    sentrix_legacy_note_lookup(name);
    result=sentrix_special_gl_lookup(name); if(result) return result;
    result=sentrix_forward_gl_lookup(name); if(result) return result;
    result=sentrix_legacy_forward_lookup(name); if(result) return result;
    result=sentrix_forward_egl_lookup(name); if(result) return result;
    return NULL;
}

void *sentrix_special_gl_lookup(const char *name) {
    if(!name) return NULL;
#define MATCH(n) if(strcmp(name,#n)==0) return (void *)n
    MATCH(glGetIntegerv); MATCH(glGetString); MATCH(glGetStringi); MATCH(glBufferStorage); MATCH(glGetError); MATCH(glCreateShader); MATCH(glDeleteShader); MATCH(glShaderSource); MATCH(glGetShaderSource); MATCH(glCreateProgram); MATCH(glDeleteProgram); MATCH(glAttachShader); MATCH(glDetachShader); MATCH(glLinkProgram); MATCH(glBindFragDataLocation); MATCH(glGetFragDataLocation); MATCH(glBindTexture); MATCH(glTexImage2D); MATCH(glBufferData); MATCH(glBufferSubData); MATCH(glCopyBufferSubData); MATCH(glDeleteBuffers); MATCH(glMapBufferRange); MATCH(glUnmapBuffer); MATCH(glDrawElementsBaseVertex); MATCH(glDrawRangeElementsBaseVertex); MATCH(glDrawElementsInstancedBaseVertex); MATCH(glMultiDrawElementsBaseVertex); MATCH(glMultiDrawArrays); MATCH(glMultiDrawElements); MATCH(glGetBufferParameteri64v); MATCH(glGetMultisamplefv); MATCH(glSampleMaski); MATCH(glFramebufferTexture); MATCH(glTexImage2DMultisample); MATCH(glTexImage3DMultisample); MATCH(glPrimitiveRestartIndex); MATCH(glProvokingVertex); MATCH(glClearDepth); MATCH(glDepthRange); MATCH(glDrawBuffer); MATCH(glGetDoublev); MATCH(glGetTexImage); MATCH(glPixelStoref); MATCH(glPointSize); MATCH(glPolygonMode); MATCH(glLogicOp); MATCH(glTexImage1D); MATCH(glTexSubImage1D); MATCH(glCopyTexImage1D); MATCH(glCopyTexSubImage1D); MATCH(glGetBufferSubData); MATCH(glMapBuffer); MATCH(glGetQueryObjectiv); MATCH(glGetActiveUniformName); MATCH(glTexBuffer); MATCH(glTexBufferRange); MATCH(glBeginConditionalRender); MATCH(glEndConditionalRender); MATCH(glClampColor); MATCH(glFramebufferTexture1D); MATCH(glFramebufferTexture3D); MATCH(glEnable); MATCH(glDisable); MATCH(glIsEnabled); MATCH(glGetVertexAttribdv); MATCH(glBindFragDataLocationIndexed); MATCH(glGetFragDataIndex); MATCH(glGetPointerv); MATCH(glEnableClientState); MATCH(glDisableClientState); MATCH(glCompressedTexImage1D); MATCH(glCompressedTexSubImage1D); MATCH(glGetCompressedTexImage); MATCH(glPointParameterf); MATCH(glPointParameteri); MATCH(glPointParameterfv); MATCH(glPointParameteriv); MATCH(glTexStorage1D); MATCH(glQueryCounter); MATCH(glGetQueryObjecti64v); MATCH(glGetQueryObjectui64v);
#undef MATCH
    return sentrix_vertex_lookup(name);
}
