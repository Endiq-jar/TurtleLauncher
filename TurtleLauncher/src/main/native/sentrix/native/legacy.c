#include "backend.h"
#include "gl.h"

static void *legacy_handle;
static int legacy_lock;
static int legacy_ready;
static int legacy_active;
static int detected;
static int detected_legacy=-1;
static void (*main_fb_size)(int *, int *);

SENTRIX_API int sentrix_mc_version_is_legacy(const char *value) {
    unsigned int major=0, minor=0, week=0, year=0; size_t i=0;
    if(!value || !value[0]) return -1;
    if(strcmp(value,"latest")==0 || strcmp(value,"release")==0 || strcmp(value,"snapshot")==0) return 0;
    if((value[0]=='b' || value[0]=='a' || value[0]=='c') && value[1]>='0' && value[1]<='9') return 1;
    if(strncmp(value,"rd-",3)==0 || strncmp(value,"inf-",4)==0 || strncmp(value,"in-",3)==0) return 1;
    while(value[i]>='0' && value[i]<='9') { if(major>999) return -1; major=major*10+(unsigned int)(value[i]-'0'); i++; }
    if(!i) return -1;
    if(value[i]=='.') {
        i++; while(value[i]>='0' && value[i]<='9') { if(minor>999) return -1; minor=minor*10+(unsigned int)(value[i]-'0'); i++; }
        if(major==1) return minor<17;
        return major<1;
    }
    if(value[i]=='w' && major>=10 && major<=99) {
        year=major; i++; while(value[i]>='0' && value[i]<='9') { if(week>99) return -1; week=week*10+(unsigned int)(value[i]-'0'); i++; }
        if(year<20) return 1;
        if(year==20) return week<45;
        return 0;
    }
    return -1;
}

static int detect_version(void) {
    static const char *keys[]={"SENTRIX_MC_VERSION","MC_VERSION","MINECRAFT_VERSION","POJAV_GAME_VERSION","FCL_GAME_VERSION","INST_MC_VER",NULL};
    static const char *markers[]={"versions/","minecraft-","minecraft_","-Dminecraft.version=","-DminecraftVersion=","--version ","--version=",NULL};
    size_t i; int result; char command[4096]; int fd; intptr_t length; char *found;
    for(i=0;keys[i];i++) { result=sentrix_mc_version_is_legacy(getenv(keys[i])); if(result>=0) return result; }
    fd=open("/proc/self/cmdline",0); if(fd<0) return -1;
    length=read(fd,command,sizeof(command)-1); close(fd); if(length<=0) return -1;
    command[length]='\0'; for(i=0;i<(size_t)length;i++) if(command[i]=='\0') command[i]=' ';
    for(i=0;markers[i];i++) { found=strstr(command,markers[i]); if(found) { result=sentrix_mc_version_is_legacy(found+strlen(markers[i])); if(result>=0) return result; } }
    if(strstr(command,"lwjgl-2.") || strstr(command,"lwjgl_util-2.")) return 1;
    return -1;
}

/* Runs on every GL call, so the environment is read only once. */
static int forced_mode(void) {
    static int cached=-1; int value=__atomic_load_n(&cached,__ATOMIC_RELAXED); const char *setting;
    if(value>=0) return value;
    setting=getenv("SENTRIX_LEGACY"); value=0;
    if(setting && (strcmp(setting,"1")==0 || strcmp(setting,"true")==0 || strcmp(setting,"legacy")==0)) value=1;
    else if(setting && (strcmp(setting,"0")==0 || strcmp(setting,"false")==0 || strcmp(setting,"modern")==0)) value=2;
    __atomic_store_n(&cached,value,__ATOMIC_RELAXED); return value;
}

SENTRIX_API int sentrix_legacy_mode(void) {
    int forced=forced_mode();
    if(forced) return forced==1;
    if(__atomic_load_n(&legacy_active,__ATOMIC_ACQUIRE)) return 1;
    if(!__atomic_load_n(&detected,__ATOMIC_ACQUIRE)) {
        int value=detect_version();
        __atomic_store_n(&detected_legacy,value,__ATOMIC_RELEASE); __atomic_store_n(&detected,1,__ATOMIC_RELEASE);
    }
    return __atomic_load_n(&detected_legacy,__ATOMIC_ACQUIRE)>0;
}

static void default_main_fb_size(int *width,int *height) {
    typedef void (*fn_t)(GLenum,GLint *); fn_t fn=(fn_t)sentrix_backend_host_gl("glGetIntegerv"); GLint viewport[4]={0};
    if(fn) fn(GL_VIEWPORT,viewport); if(width) *width=viewport[2]; if(height) *height=viewport[3];
}

static void *open_legacy(void) {
    const char *override=getenv("SENTRIX_LEGACY_LIBRARY"); Dl_info info; char path[4096]; const char *slash; size_t prefix; void *handle=NULL;
    if(override && override[0]) { handle=dlopen(override,RTLD_NOW|RTLD_LOCAL); if(handle) return handle; }
    if(dladdr((const void *)sentrix_version,&info) && info.dli_fname) {
        slash=strrchr(info.dli_fname,'/'); if(slash) { prefix=(size_t)(slash-info.dli_fname)+1; if(prefix+sizeof("libsentrix_legacy.so")<=sizeof(path)) { memcpy(path,info.dli_fname,prefix); memcpy(path+prefix,"libsentrix_legacy.so",sizeof("libsentrix_legacy.so")); handle=dlopen(path,RTLD_NOW|RTLD_LOCAL); if(handle) return handle; } }
    }
    handle=dlopen("libsentrix_legacy.so",RTLD_NOW|RTLD_LOCAL); if(handle) return handle;
    handle=dlopen("libgl4es_114.so",RTLD_NOW|RTLD_LOCAL); if(handle) return handle;
    return dlopen("libgl4es.so",RTLD_NOW|RTLD_LOCAL);
}

static int context_current(void) {
    typedef void *(*fn_t)(void); fn_t fn;
    if(sentrix_current_context()) return 1;
    fn=(fn_t)sentrix_backend_egl("eglGetCurrentContext"); return fn && fn()!=NULL;
}

static void initialize_legacy(void) {
    typedef void (*set_proc_t)(void *(*)(const char *)); typedef void (*set_size_t)(void (*)(int *,int *)); typedef void (*init_t)(void);
    set_proc_t set_proc; set_size_t set_size; init_t init;
    if(__atomic_load_n(&legacy_ready,__ATOMIC_ACQUIRE)) return;
    if(!context_current()) return;
    sentrix_lock(&legacy_lock);
    if(!legacy_ready) {
        if(!legacy_handle) __atomic_store_n(&legacy_handle,open_legacy(),__ATOMIC_RELEASE);
        if(legacy_handle) {
            set_proc=(set_proc_t)dlsym(legacy_handle,"set_getprocaddress");
            set_size=(set_size_t)dlsym(legacy_handle,"set_getmainfbsize");
            init=(init_t)dlsym(legacy_handle,"initialize_gl4es");
            if(set_proc) set_proc(sentrix_backend_host_gl);
            if(set_size) set_size(main_fb_size?main_fb_size:default_main_fb_size);
            if(init) init();
            __atomic_store_n(&legacy_ready,1,__ATOMIC_RELEASE);
        }
    }
    sentrix_unlock(&legacy_lock);
}

void *sentrix_legacy_lookup(const char *name) {
    void *result; typedef void *(*proc_t)(const char *); proc_t proc;
    if(!name || !name[0]) return NULL;
    if(!__atomic_load_n(&legacy_handle,__ATOMIC_ACQUIRE)) { sentrix_lock(&legacy_lock); if(!legacy_handle) __atomic_store_n(&legacy_handle,open_legacy(),__ATOMIC_RELEASE); sentrix_unlock(&legacy_lock); }
    if(!legacy_handle) return NULL;
    result=dlsym(legacy_handle,name); if(result) return result;
    if(name[0]!='g' || name[1]!='l') return NULL;
    proc=(proc_t)dlsym(legacy_handle,"gl4es_GetProcAddress");
    return proc?proc(name):NULL;
}

void sentrix_legacy_note_lookup(const char *name) {
    const char *setting=getenv("SENTRIX_LEGACY");
    if(setting && strcmp(setting,"auto")!=0) return;
    if(!name || !(strcmp(name,"glBegin")==0 || strcmp(name,"glEnd")==0 || strcmp(name,"glMatrixMode")==0 || strcmp(name,"glLoadIdentity")==0 || strcmp(name,"glVertex3f")==0 || strcmp(name,"glEnableClientState")==0)) return;
    if(!sentrix_legacy_mode() && __atomic_load_n(&detected_legacy,__ATOMIC_ACQUIRE)<0) __atomic_store_n(&legacy_active,1,__ATOMIC_RELEASE);
}

void *sentrix_legacy_call(const char *name) {
    const char *setting=getenv("SENTRIX_LEGACY");
    if(setting && strcmp(setting,"auto")!=0 && strcmp(setting,"1")!=0 && strcmp(setting,"true")!=0 && strcmp(setting,"legacy")!=0) return NULL;
    if(!sentrix_legacy_mode() && __atomic_load_n(&detected_legacy,__ATOMIC_ACQUIRE)<0) __atomic_store_n(&legacy_active,1,__ATOMIC_RELEASE);
    if(!sentrix_legacy_mode()) return NULL;
    if(!__atomic_load_n(&legacy_ready,__ATOMIC_ACQUIRE)) { initialize_legacy(); if(!__atomic_load_n(&legacy_ready,__ATOMIC_ACQUIRE)) return NULL; }
    return sentrix_legacy_lookup(name);
}

void sentrix_legacy_context_ready(void) {
    if(sentrix_legacy_mode()) initialize_legacy();
}

SENTRIX_API void set_getmainfbsize(void (*callback)(int *,int *)) {
    typedef void (*fn_t)(void (*)(int *,int *)); fn_t fn;
    main_fb_size=callback;
    if(legacy_handle) { fn=(fn_t)dlsym(legacy_handle,"set_getmainfbsize"); if(fn) fn(callback?callback:default_main_fb_size); }
}

SENTRIX_API int sentrix_legacy_available(void) { if(!legacy_handle) sentrix_legacy_lookup("glBegin"); if(context_current()) initialize_legacy(); return legacy_handle!=NULL; }
