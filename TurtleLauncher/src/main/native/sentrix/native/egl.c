#include "egl.h"
#include "backend.h"

#define EGL_FORWARD(return_type,name,signature,args,call,fallback) \
SENTRIX_API return_type name signature { \
    static void *slot; \
    return_type (*fn) args = (return_type (*) args)sentrix_egl_resolve(#name,&slot); \
    if (fn) return fn call; \
    return fallback; \
}
#define EGL_VOID(name,signature,args,call) \
SENTRIX_API void name signature { \
    static void *slot; \
    void (*fn) args = (void (*) args)sentrix_egl_resolve(#name,&slot); \
    if (fn) fn call; \
}

EGL_FORWARD(EGLDisplay,eglGetDisplay,(EGLNativeDisplayType display),(EGLNativeDisplayType),(display),EGL_NO_DISPLAY)
EGL_FORWARD(EGLBoolean,eglInitialize,(EGLDisplay display,EGLint *major,EGLint *minor),(EGLDisplay,EGLint *,EGLint *),(display,major,minor),EGL_FALSE)
EGL_FORWARD(EGLBoolean,eglTerminate,(EGLDisplay display),(EGLDisplay),(display),EGL_FALSE)
EGL_FORWARD(const char *,eglQueryString,(EGLDisplay display,EGLint name),(EGLDisplay,EGLint),(display,name),NULL)
EGL_FORWARD(EGLBoolean,eglGetConfigs,(EGLDisplay display,EGLConfig *configs,EGLint size,EGLint *count),(EGLDisplay,EGLConfig *,EGLint,EGLint *),(display,configs,size,count),EGL_FALSE)
EGL_FORWARD(EGLBoolean,eglGetConfigAttrib,(EGLDisplay display,EGLConfig config,EGLint attribute,EGLint *value),(EGLDisplay,EGLConfig,EGLint,EGLint *),(display,config,attribute,value),EGL_FALSE)
EGL_FORWARD(EGLSurface,eglCreatePbufferSurface,(EGLDisplay display,EGLConfig config,const EGLint *attribs),(EGLDisplay,EGLConfig,const EGLint *),(display,config,attribs),EGL_NO_SURFACE)
EGL_FORWARD(EGLSurface,eglCreatePixmapSurface,(EGLDisplay display,EGLConfig config,EGLNativePixmapType pixmap,const EGLint *attribs),(EGLDisplay,EGLConfig,EGLNativePixmapType,const EGLint *),(display,config,pixmap,attribs),EGL_NO_SURFACE)
EGL_FORWARD(EGLBoolean,eglDestroySurface,(EGLDisplay display,EGLSurface surface),(EGLDisplay,EGLSurface),(display,surface),EGL_FALSE)
EGL_FORWARD(EGLBoolean,eglQuerySurface,(EGLDisplay display,EGLSurface surface,EGLint attribute,EGLint *value),(EGLDisplay,EGLSurface,EGLint,EGLint *),(display,surface,attribute,value),EGL_FALSE)
EGL_FORWARD(EGLBoolean,eglBindAPI,(EGLenum api),(EGLenum),(api),EGL_FALSE)
EGL_FORWARD(EGLenum,eglQueryAPI,(void),(void),(),0)
EGL_FORWARD(EGLBoolean,eglWaitClient,(void),(void),(),EGL_FALSE)
EGL_FORWARD(EGLBoolean,eglReleaseThread,(void),(void),(),EGL_FALSE)
EGL_FORWARD(EGLBoolean,eglDestroyContext,(EGLDisplay display,EGLContext context),(EGLDisplay,EGLContext),(display,context),EGL_FALSE)
EGL_FORWARD(EGLContext,eglGetCurrentContext,(void),(void),(),EGL_NO_CONTEXT)
EGL_FORWARD(EGLSurface,eglGetCurrentSurface,(EGLint readdraw),(EGLint),(readdraw),EGL_NO_SURFACE)
EGL_FORWARD(EGLDisplay,eglGetCurrentDisplay,(void),(void),(),EGL_NO_DISPLAY)
EGL_FORWARD(EGLBoolean,eglQueryContext,(EGLDisplay display,EGLContext context,EGLint attribute,EGLint *value),(EGLDisplay,EGLContext,EGLint,EGLint *),(display,context,attribute,value),EGL_FALSE)
EGL_FORWARD(EGLBoolean,eglWaitGL,(void),(void),(),EGL_FALSE)
EGL_FORWARD(EGLBoolean,eglWaitNative,(EGLint engine),(EGLint),(engine),EGL_FALSE)
EGL_FORWARD(EGLBoolean,eglSwapBuffers,(EGLDisplay display,EGLSurface surface),(EGLDisplay,EGLSurface),(display,surface),EGL_FALSE)
EGL_FORWARD(EGLBoolean,eglCopyBuffers,(EGLDisplay display,EGLSurface surface,EGLNativePixmapType target),(EGLDisplay,EGLSurface,EGLNativePixmapType),(display,surface,target),EGL_FALSE)
EGL_FORWARD(EGLint,eglGetError,(void),(void),(),EGL_NOT_INITIALIZED)

SENTRIX_API EGLBoolean eglChooseConfig(EGLDisplay display, const EGLint *attribs, EGLConfig *configs, EGLint size, EGLint *count) {
    typedef EGLBoolean (*fn_t)(EGLDisplay,const EGLint *,EGLConfig *,EGLint,EGLint *); static void *slot; fn_t fn=(fn_t)sentrix_egl_resolve("eglChooseConfig",&slot); EGLBoolean result; EGLint copy[64]; size_t i=0,j=0; int changed=0,found=0; const char *setting=sentrix_config_string("SENTRIX_ES_VERSION","auto");
    if(!fn) return EGL_FALSE;
    if(strcmp(setting,"2")==0) return fn(display,attribs,configs,size,count);
    if(attribs) while(i<63 && attribs[i]!=EGL_NONE) { copy[j++]=attribs[i]; if(i+1<63) { copy[j++]=attribs[i+1]; if(attribs[i]==EGL_RENDERABLE_TYPE) { found=1; if(!(attribs[i+1]&EGL_OPENGL_ES3_BIT)) { copy[j-1]=(attribs[i+1]&~EGL_OPENGL_ES2_BIT)|EGL_OPENGL_ES3_BIT; changed=1; } } } i+=2; }
    if(!found && j+3<64) { copy[j++]=EGL_RENDERABLE_TYPE; copy[j++]=EGL_OPENGL_ES3_BIT; changed=1; }
    if(!changed) return fn(display,attribs,configs,size,count);
    copy[j]=EGL_NONE; result=fn(display,copy,configs,size,count);
    if(result && (!count || *count>0)) return result;
    return fn(display,attribs,configs,size,count);
}

/* Desktop GL does not sRGB-encode the window unless GL_FRAMEBUFFER_SRGB is on.
 * GLES always encodes into an sRGB surface, which washes out Minecraft's
 * colours, so the window surface is forced to linear on the modern path. */
SENTRIX_API EGLSurface eglCreateWindowSurface(EGLDisplay display,EGLConfig config,EGLNativeWindowType window,const EGLint *attribs) {
    typedef EGLSurface (*fn_t)(EGLDisplay,EGLConfig,EGLNativeWindowType,const EGLint *); static void *slot; fn_t fn=(fn_t)sentrix_egl_resolve("eglCreateWindowSurface",&slot); EGLint copy[64]; size_t i=0; int changed=0;
    if(!fn) return EGL_NO_SURFACE;
    if(!attribs || sentrix_legacy_mode()) return fn(display,config,window,attribs);
    while(i<62 && attribs[i]!=EGL_NONE) { copy[i]=attribs[i]; copy[i+1]=attribs[i+1]; if(attribs[i]==0x309D /* EGL_GL_COLORSPACE */ && attribs[i+1]==0x3089 /* sRGB */) { copy[i+1]=0x308A /* linear */; changed=1; } i+=2; }
    if(!changed || attribs[i]!=EGL_NONE) return fn(display,config,window,attribs);
    copy[i]=EGL_NONE; return fn(display,config,window,copy);
}

SENTRIX_API EGLContext eglCreateContext(EGLDisplay display, EGLConfig config, EGLContext share, const EGLint *attribs) {
    typedef EGLContext (*fn_t)(EGLDisplay,EGLConfig,EGLContext,const EGLint *); static void *slot; fn_t fn=(fn_t)sentrix_egl_resolve("eglCreateContext",&slot); EGLContext result; EGLint copy[64]; size_t i=0,j=0; int requested=0,explicit_minor=0,version; const char *setting;
    if(!fn) return EGL_NO_CONTEXT;
    setting=sentrix_config_string("SENTRIX_ES_VERSION","auto");
    if(strcmp(setting,"2")==0) { if(!attribs) { EGLint defaults[]={EGL_CONTEXT_CLIENT_VERSION,2,EGL_NONE}; return fn(display,config,share,defaults); } return fn(display,config,share,attribs); }
    if(attribs) while(i<63 && attribs[i]!=EGL_NONE) { copy[j++]=attribs[i]; if(i+1<63) { copy[j++]=attribs[i+1]; if(attribs[i]==EGL_CONTEXT_CLIENT_VERSION) requested=attribs[i+1]; if(attribs[i]==EGL_CONTEXT_MINOR_VERSION) explicit_minor=1; } i+=2; }
    copy[j]=EGL_NONE;
    if(explicit_minor) return fn(display,config,share,attribs);
    if(requested && requested<3) { for(i=0;i<j;i+=2) if(copy[i]==EGL_CONTEXT_CLIENT_VERSION) copy[i+1]=3; requested=3; }
    if(!requested && j+3<64) { copy[j++]=EGL_CONTEXT_CLIENT_VERSION; copy[j++]=3; copy[j]=EGL_NONE; requested=3; }
    if(strcmp(setting,"32")==0 || strcmp(setting,"3.2")==0) version=2;
    else if(strcmp(setting,"31")==0 || strcmp(setting,"3.1")==0) version=1;
    else if(strcmp(setting,"3")==0 || strcmp(setting,"30")==0 || strcmp(setting,"3.0")==0) version=0;
    else if(strcmp(setting,"auto")==0) version=2;
    else version=2;
    if(version>0) {
        if(j+3<64) { copy[j++]=EGL_CONTEXT_MINOR_VERSION; copy[j++]=version; copy[j]=EGL_NONE; }
        result=fn(display,config,share,copy); if(result) return result;
        if(strcmp(setting,"auto")!=0) return result;
        if(version==2) { copy[j-1]=1; result=fn(display,config,share,copy); if(result) return result; }
        j-=2; copy[j]=EGL_NONE;
    }
    return fn(display,config,share,copy);
}

SENTRIX_API EGLBoolean eglMakeCurrent(EGLDisplay display,EGLSurface draw,EGLSurface read,EGLContext context) {
    typedef EGLBoolean (*fn_t)(EGLDisplay,EGLSurface,EGLSurface,EGLContext); static void *slot; fn_t fn=(fn_t)sentrix_egl_resolve("eglMakeCurrent",&slot); EGLBoolean result=fn?fn(display,draw,read,context):EGL_FALSE; if(result) { sentrix_set_current_context(context); if(context) { sentrix_legacy_context_ready(); sentrix_disable_srgb_encode(); } } return result;
}

SENTRIX_API EGLBoolean eglSwapInterval(EGLDisplay display,EGLint interval) {
    typedef EGLBoolean (*fn_t)(EGLDisplay,EGLint); static void *slot; fn_t fn=(fn_t)sentrix_egl_resolve("eglSwapInterval",&slot); const char *setting=sentrix_config_string("SENTRIX_VSYNC","auto"); if(strcmp(setting,"0")==0) interval=0; else if(strcmp(setting,"1")==0) interval=1; return fn?fn(display,interval):EGL_FALSE;
}

SENTRIX_API __eglMustCastToProperFunctionPointerType eglGetProcAddress(const char *name) {
    void *own=sentrix_lookup(name); if(own) return (__eglMustCastToProperFunctionPointerType)own;
    if(name && strncmp(name,"gl",2)==0) { void *legacy=sentrix_legacy_mode()?sentrix_legacy_lookup(name):NULL; if(legacy) return (__eglMustCastToProperFunctionPointerType)legacy; return (__eglMustCastToProperFunctionPointerType)sentrix_backend_host_gl(name); }
    if(name && strncmp(name,"egl",3)==0) return (__eglMustCastToProperFunctionPointerType)sentrix_backend_egl(name);
    return NULL;
}

SENTRIX_API void *glXGetProcAddress(const unsigned char *name) { return (void *)eglGetProcAddress((const char *)name); }
SENTRIX_API void *glXGetProcAddressARB(const unsigned char *name) { return glXGetProcAddress(name); }

void *sentrix_forward_egl_lookup(const char *name) {
    if(!name) return NULL;
#define MATCH(n) if(strcmp(name,#n)==0) return (void *)n
    MATCH(eglGetDisplay); MATCH(eglInitialize); MATCH(eglTerminate); MATCH(eglQueryString); MATCH(eglGetConfigs); MATCH(eglChooseConfig); MATCH(eglGetConfigAttrib); MATCH(eglCreateWindowSurface); MATCH(eglCreatePbufferSurface); MATCH(eglCreatePixmapSurface); MATCH(eglDestroySurface); MATCH(eglQuerySurface); MATCH(eglBindAPI); MATCH(eglQueryAPI); MATCH(eglWaitClient); MATCH(eglReleaseThread); MATCH(eglCreateContext); MATCH(eglDestroyContext); MATCH(eglMakeCurrent); MATCH(eglGetCurrentContext); MATCH(eglGetCurrentSurface); MATCH(eglGetCurrentDisplay); MATCH(eglQueryContext); MATCH(eglWaitGL); MATCH(eglWaitNative); MATCH(eglSwapBuffers); MATCH(eglCopyBuffers); MATCH(eglSwapInterval); MATCH(eglGetError); MATCH(eglGetProcAddress); MATCH(glXGetProcAddress); MATCH(glXGetProcAddressARB);
#undef MATCH
    return NULL;
}
