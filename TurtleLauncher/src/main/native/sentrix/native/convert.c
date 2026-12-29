/* A small GLSL type checker. Desktop GLSL converts int to float (and int to
 * uint) implicitly; GLSL ES does not, and most phone drivers have no extension
 * for it. This walks declarations and expressions, works out their types and
 * wraps the operands that need it in float()/vecN()/uint() constructors.
 * Anything it cannot type is left exactly as it was. */
#include "convert.h"
#include "platform.h"

enum { K_UNKNOWN, K_VOID, K_BOOL, K_INT, K_UINT, K_FLOAT, K_STRUCT, K_SAMPLER };

/* n: vector size or matrix rows; cols: matrix columns (0 = not a matrix);
 * arr: array flag; ref: struct index, or sampler result kind. */
typedef struct { unsigned char kind, n, cols, arr; short ref; } Type;
typedef struct { const char *p; int len; } Token;
typedef struct { Token name; Type type; } Symbol;
typedef struct { Token name; int first, count; Type ret; } Function;
typedef struct { Token name; int first, count; } Struct;
typedef struct { size_t at; int order, closing; const char *text; } Edit;

#define MAX_SYMBOLS 2048
#define MAX_FUNCTIONS 256
#define MAX_PARAMS 1024
#define MAX_STRUCTS 64
#define MAX_MEMBERS 512
#define MAX_EDITS 4096
#define MAX_TOKENS 40000
#define MAX_DEPTH 64

typedef struct {
    const char *source;
    Token *tok; int count, at, depth;
    Symbol sym[MAX_SYMBOLS]; int nsym;
    Function fn[MAX_FUNCTIONS]; int nfn;
    Type param[MAX_PARAMS]; int nparam;
    Struct st[MAX_STRUCTS]; int nst;
    Symbol member[MAX_MEMBERS]; int nmember;
    Edit edit[MAX_EDITS]; int nedit;
} Ctx;

typedef struct { Type type; int first, last; } Value;

static const Type unknown_type={K_UNKNOWN,0,0,0,0};
static Type make_type(int kind,int n) { Type t=unknown_type; t.kind=(unsigned char)kind; t.n=(unsigned char)n; return t; }
static int is_digit(char c) { return c>='0' && c<='9'; }
static int is_alpha(char c) { return (c>='a' && c<='z') || (c>='A' && c<='Z') || c=='_'; }
static int eq(Token t,const char *s) { size_t n=strlen(s); return (size_t)t.len==n && memcmp(t.p,s,n)==0; }
static int same(Token a,Token b) { return a.len==b.len && memcmp(a.p,b.p,(size_t)a.len)==0; }
static int starts(Token t,const char *s) { size_t n=strlen(s); return (size_t)t.len>=n && memcmp(t.p,s,n)==0; }
static Token peek(const Ctx *c,int ahead) { Token none={"",0}; return c->at+ahead<c->count?c->tok[c->at+ahead]:none; }
static int at_is(const Ctx *c,const char *s) { return eq(peek(c,0),s); }
static int accept(Ctx *c,const char *s) { if(!at_is(c,s)) return 0; c->at++; return 1; }

static void add_symbol(Ctx *c,Token name,Type type) { if(c->nsym<MAX_SYMBOLS) { c->sym[c->nsym].name=name; c->sym[c->nsym].type=type; c->nsym++; } }

/* ---- types ---- */
static int builtin_type(Token t,Type *out) {
    int n;
    if(eq(t,"void")) { *out=make_type(K_VOID,1); return 1; }
    if(eq(t,"float")) { *out=make_type(K_FLOAT,1); return 1; }
    if(eq(t,"int")) { *out=make_type(K_INT,1); return 1; }
    if(eq(t,"uint")) { *out=make_type(K_UINT,1); return 1; }
    if(eq(t,"bool")) { *out=make_type(K_BOOL,1); return 1; }
    n=t.len?t.p[t.len-1]-'0':0;
    if(t.len==4 && starts(t,"vec") && n>=2 && n<=4) { *out=make_type(K_FLOAT,n); return 1; }
    if(t.len==5 && n>=2 && n<=4 && memcmp(t.p+1,"vec",3)==0) {
        if(t.p[0]=='i') { *out=make_type(K_INT,n); return 1; }
        if(t.p[0]=='u') { *out=make_type(K_UINT,n); return 1; }
        if(t.p[0]=='b') { *out=make_type(K_BOOL,n); return 1; }
    }
    if(starts(t,"mat") && (t.len==4 || (t.len==6 && t.p[4]=='x'))) {
        int cols=t.p[3]-'0', rows=t.len==6?t.p[5]-'0':cols;
        if(cols>=2 && cols<=4 && rows>=2 && rows<=4) { *out=make_type(K_FLOAT,rows); out->cols=(unsigned char)cols; return 1; }
    }
    if(starts(t,"sampler") || starts(t,"isampler") || starts(t,"usampler")) {
        int i; *out=make_type(K_SAMPLER,1); out->ref=t.p[0]=='i'?K_INT:t.p[0]=='u'?K_UINT:K_FLOAT;
        for(i=0;i+6<=t.len;i++) if(memcmp(t.p+i,"Shadow",6)==0) out->ref=-1;
        return 1;
    }
    return 0;
}
static int type_name(const Ctx *c,Token t,Type *out) {
    int i; if(builtin_type(t,out)) return 1;
    for(i=c->nst-1;i>=0;i--) if(same(c->st[i].name,t)) { *out=make_type(K_STRUCT,1); out->ref=(short)i; return 1; }
    return 0;
}
static const char *constructor(int kind,int n) {
    static const char *f[]={"float(","vec2(","vec3(","vec4("}, *u[]={"uint(","uvec2(","uvec3(","uvec4("};
    if(n<1 || n>4) return NULL;
    return kind==K_FLOAT?f[n-1]:kind==K_UINT?u[n-1]:NULL;
}

/* ---- edits ---- */
static int convertible(Type from,int kind) {
    if(from.arr || from.cols) return 0;
    if(kind==K_FLOAT) return from.kind==K_INT || from.kind==K_UINT;
    if(kind==K_UINT) return from.kind==K_INT;
    return 0;
}
static void wrap(Ctx *c,Value *v,int kind) {
    const char *open; size_t start,end;
    if(!convertible(v->type,kind) || v->first<0 || v->last<v->first || v->last>=c->count || c->nedit+2>MAX_EDITS) return;
    open=constructor(kind,v->type.n); if(!open) return;
    start=(size_t)(c->tok[v->first].p-c->source); end=(size_t)(c->tok[v->last].p-c->source)+(size_t)c->tok[v->last].len;
    c->edit[c->nedit].at=start; c->edit[c->nedit].order=c->nedit; c->edit[c->nedit].closing=0; c->edit[c->nedit].text=open; c->nedit++;
    c->edit[c->nedit].at=end; c->edit[c->nedit].order=c->nedit; c->edit[c->nedit].closing=1; c->edit[c->nedit].text=")"; c->nedit++;
    v->type.kind=(unsigned char)kind;
}
/* Brings two operands to a common component type. */
static int unify(Ctx *c,Value *a,Value *b) {
    int ka=a->type.kind, kb=b->type.kind;
    if(ka==K_FLOAT && (kb==K_INT || kb==K_UINT)) wrap(c,b,K_FLOAT);
    else if(kb==K_FLOAT && (ka==K_INT || ka==K_UINT)) wrap(c,a,K_FLOAT);
    else if(ka==K_UINT && kb==K_INT) wrap(c,b,K_UINT);
    else if(kb==K_UINT && ka==K_INT) wrap(c,a,K_UINT);
    return a->type.kind;
}

static Value expression(Ctx *c);
static Value assignment(Ctx *c);
static Value unary(Ctx *c);

/* ---- built-in functions ---- */
static int in_list(Token t,const char *list) {
    const char *p=list;
    while(*p) { const char *q=p; while(*q && *q!=' ') q++; if((int)(q-p)==t.len && memcmp(p,t.p,(size_t)t.len)==0) return 1; p=*q?q+1:q; }
    return 0;
}
static Type builtin_call(Ctx *c,Token name,Value *args,int n) {
    int i,first_float=-1,size=1; Type result=unknown_type;
    if(n>0) result=args[0].type;
    for(i=0;i<n;i++) if(args[i].type.kind==K_FLOAT && first_float<0) first_float=i;
    for(i=0;i<n;i++) if(!args[i].type.cols && args[i].type.n>size && args[i].type.kind!=K_SAMPLER) size=args[i].type.n;

    if(in_list(name,"radians degrees sin cos tan asin acos atan sinh cosh tanh asinh acosh atanh pow exp log exp2 log2 sqrt inversesqrt floor trunc round roundEven ceil fract mod step smoothstep length distance dot cross normalize faceforward reflect refract fma isnan isinf dFdx dFdy fwidth")) {
        for(i=0;i<n;i++) wrap(c,&args[i],K_FLOAT);
        if(in_list(name,"length distance dot")) return make_type(K_FLOAT,1);
        if(eq(name,"cross")) return make_type(K_FLOAT,3);
        if(in_list(name,"isnan isinf")) return make_type(K_BOOL,n?args[0].type.n:1);
        return make_type(K_FLOAT,size);
    }
    if(in_list(name,"min max clamp abs sign mix")) {
        if(eq(name,"mix")) { for(i=0;i<n;i++) if(args[i].type.kind!=K_BOOL && (first_float>=0 || i==2)) wrap(c,&args[i],K_FLOAT); }
        else if(first_float>=0) for(i=0;i<n;i++) wrap(c,&args[i],K_FLOAT);
        else for(i=1;i<n;i++) if(args[0].type.kind==K_UINT) wrap(c,&args[i],K_UINT);
        if(n) { result=args[0].type; result.n=(unsigned char)size; }
        return result;
    }
    if(starts(name,"texture") || starts(name,"texelFetch") || starts(name,"shadow")) {
        if(eq(name,"textureSize")) { if(n && args[0].type.kind==K_SAMPLER) return make_type(K_INT,2); return unknown_type; }
        if(starts(name,"texture") && !starts(name,"textureGather")) {
            /* coordinate, bias, lod and gradients are floats; offsets stay int */
            int offset=-1;
            if(eq(name,"textureOffset") || eq(name,"textureProjOffset")) offset=2;
            else if(eq(name,"textureLodOffset")) offset=3;
            else if(eq(name,"textureGradOffset")) offset=4;
            for(i=1;i<n;i++) if(i!=offset) wrap(c,&args[i],K_FLOAT);
        } else if(starts(name,"textureGather") && n>1) wrap(c,&args[1],K_FLOAT);
        if(!n || args[0].type.kind!=K_SAMPLER) return unknown_type;
        if(args[0].type.ref<0) return eq(name,"textureGather")?make_type(K_FLOAT,4):make_type(K_FLOAT,1);
        return make_type(args[0].type.ref,4);
    }
    if(in_list(name,"any all not")) return eq(name,"not")?result:make_type(K_BOOL,1);
    if(in_list(name,"lessThan lessThanEqual greaterThan greaterThanEqual equal notEqual")) { if(n==2) unify(c,&args[0],&args[1]); return make_type(K_BOOL,n?args[0].type.n:1); }
    if(in_list(name,"floatBitsToInt")) return make_type(K_INT,size);
    if(in_list(name,"floatBitsToUint")) return make_type(K_UINT,size);
    if(in_list(name,"intBitsToFloat uintBitsToFloat")) return make_type(K_FLOAT,size);
    if(in_list(name,"inverse matrixCompMult")) return result;
    if(eq(name,"transpose") && n && result.cols) { unsigned char rows=result.n; result.n=result.cols; result.cols=rows; return result; }
    if(eq(name,"determinant")) return make_type(K_FLOAT,1);
    if(in_list(name,"unpackUnorm4x8 unpackSnorm4x8")) return make_type(K_FLOAT,4);
    if(in_list(name,"unpackUnorm2x16 unpackSnorm2x16 unpackHalf2x16")) return make_type(K_FLOAT,2);
    if(in_list(name,"packUnorm4x8 packSnorm4x8 packUnorm2x16 packSnorm2x16 packHalf2x16")) return make_type(K_UINT,1);
    return unknown_type;
}

static Type user_call(Ctx *c,Token name,Value *args,int n,int *found) {
    int f,i,best=-1,best_cost=1000; *found=0;
    for(f=0;f<c->nfn;f++) {
        int cost=0;
        if(!same(c->fn[f].name,name)) continue;
        *found=1;
        if(c->fn[f].count!=n) continue;
        for(i=0;i<n;i++) {
            Type want=c->param[c->fn[f].first+i], have=args[i].type;
            if(have.kind==K_UNKNOWN || have.kind==want.kind) { if(have.kind!=K_UNKNOWN && have.n!=want.n) break; continue; }
            if(!convertible(have,want.kind) || have.n!=want.n) break;
            cost++;
        }
        if(i==n && cost<best_cost) { best=f; best_cost=cost; }
    }
    if(best<0) return unknown_type;
    for(i=0;i<n;i++) wrap(c,&args[i],c->param[c->fn[best].first+i].kind);
    return c->fn[best].ret;
}

/* ---- expressions ---- */
static int parse_arguments(Ctx *c,Value *args,int max) {
    int n=0;
    if(accept(c,")")) return 0;
    if(at_is(c,"void") && eq(peek(c,1),")")) { c->at+=2; return 0; }
    for(;;) {
        Value v=assignment(c); if(n<max) args[n]=v; n++;
        if(accept(c,",")) continue;
        accept(c,")"); break;
    }
    return n<max?n:max;
}

static int number_kind(Token t) {
    int i, hex=t.len>1 && t.p[0]=='0' && (t.p[1]=='x' || t.p[1]=='X');
    if(!hex) for(i=0;i<t.len;i++) if(t.p[i]=='.' || t.p[i]=='e' || t.p[i]=='E' || t.p[i]=='f' || t.p[i]=='F') return K_FLOAT;
    return t.len && (t.p[t.len-1]=='u' || t.p[t.len-1]=='U')?K_UINT:K_INT;
}

static Value primary(Ctx *c) {
    Value v; Token t=peek(c,0); Type type; int i;
    v.type=unknown_type; v.first=c->at; v.last=c->at;
    if(!t.len) return v;
    if(eq(t,"(")) { c->at++; v.type=expression(c).type; v.last=c->at; accept(c,")"); return v; }
    if(is_digit(t.p[0]) || (t.p[0]=='.' && t.len>1)) { c->at++; v.type=make_type(number_kind(t),1); return v; }
    if(eq(t,"true") || eq(t,"false")) { c->at++; v.type=make_type(K_BOOL,1); return v; }
    if(!is_alpha(t.p[0])) return v; /* punctuation is left for the caller */
    c->at++;
    if(type_name(c,t,&type)) {
        int array=0;
        if(accept(c,"[")) { array=1; if(!at_is(c,"]")) expression(c); accept(c,"]"); }
        if(at_is(c,"(")) {
            Value args[64]; int n,i; c->at++; n=parse_arguments(c,args,64);
            /* array and struct constructors, unlike vec/float ones, need exact types */
            if(array && !type.cols) for(i=0;i<n;i++) wrap(c,&args[i],type.kind);
            else if(type.kind==K_STRUCT) for(i=0;i<n && i<c->st[type.ref].count;i++) wrap(c,&args[i],c->member[c->st[type.ref].first+i].type.kind);
            v.type=type; v.type.arr=(unsigned char)array; v.last=c->at-1;
        }
        return v;
    }
    if(at_is(c,"(")) {
        Value args[16]; int n,found=0; c->at++; n=parse_arguments(c,args,16);
        v.type=user_call(c,t,args,n,&found);
        if(!found) v.type=builtin_call(c,t,args,n);
        v.last=c->at-1; return v;
    }
    for(i=c->nsym-1;i>=0;i--) if(same(c->sym[i].name,t)) { v.type=c->sym[i].type; break; }
    return v;
}

static int swizzle_length(Token t) {
    int i; if(t.len<1 || t.len>4) return 0;
    for(i=0;i<t.len;i++) { char ch=t.p[i]; if(ch!='x' && ch!='y' && ch!='z' && ch!='w' && ch!='r' && ch!='g' && ch!='b' && ch!='a' && ch!='s' && ch!='t' && ch!='p' && ch!='q') return 0; }
    return t.len;
}

static Value postfix(Ctx *c) {
    Value v=primary(c);
    for(;;) {
        if(accept(c,"[")) {
            if(!at_is(c,"]")) expression(c);
            v.last=c->at; accept(c,"]");
            if(v.type.arr) v.type.arr=0;
            else if(v.type.cols) v.type.cols=0;
            else if(v.type.n>1) v.type.n=1;
            else v.type=unknown_type;
        } else if(at_is(c,".")) {
            Token m; c->at++; m=peek(c,0); v.last=c->at; c->at++;
            if(at_is(c,"(")) { Value args[4]; c->at++; parse_arguments(c,args,4); v.last=c->at-1; v.type=eq(m,"length")?make_type(K_INT,1):unknown_type; }
            else if(v.type.kind==K_STRUCT && !v.type.arr) {
                const Struct *s=&c->st[v.type.ref]; int i; Type found=unknown_type;
                for(i=0;i<s->count;i++) if(same(c->member[s->first+i].name,m)) found=c->member[s->first+i].type;
                v.type=found;
            } else if(v.type.kind>=K_BOOL && v.type.kind<=K_FLOAT && !v.type.cols && !v.type.arr && swizzle_length(m)) v.type.n=(unsigned char)swizzle_length(m);
            else v.type=unknown_type;
        } else if(at_is(c,"++") || at_is(c,"--")) { v.last=c->at; c->at++; }
        else return v;
    }
}

static Value unary(Ctx *c) {
    Value v; int start=c->at;
    if(c->depth>=MAX_DEPTH) { v.type=unknown_type; v.first=v.last=c->at; if(c->at<c->count) c->at++; return v; }
    if(at_is(c,"-") || at_is(c,"+") || at_is(c,"!") || at_is(c,"~") || at_is(c,"++") || at_is(c,"--")) {
        int negate=at_is(c,"!"); c->at++; c->depth++; v=unary(c); c->depth--; v.first=start; if(negate) v.type=make_type(K_BOOL,1); return v;
    }
    c->depth++; v=postfix(c); c->depth--; return v;
}

static int precedence(Token t) {
    if(eq(t,"*") || eq(t,"/") || eq(t,"%")) return 10;
    if(eq(t,"+") || eq(t,"-")) return 9;
    if(eq(t,"<<") || eq(t,">>")) return 8;
    if(eq(t,"<") || eq(t,">") || eq(t,"<=") || eq(t,">=")) return 7;
    if(eq(t,"==") || eq(t,"!=")) return 6;
    if(eq(t,"&")) return 5;
    if(eq(t,"^")) return 4;
    if(eq(t,"|")) return 3;
    if(eq(t,"&&")) return 2;
    if(eq(t,"^^")) return 2;
    if(eq(t,"||")) return 1;
    return 0;
}

static Type arithmetic_result(Token op,Type a,Type b) {
    Type r;
    if(a.kind==K_UNKNOWN || b.kind==K_UNKNOWN) return unknown_type;
    if(eq(op,"*") && (a.cols || b.cols)) {
        if(a.cols && b.cols) { r=a; r.cols=b.cols; return r; }
        if(a.cols) { if(b.n==1) return a; return make_type(K_FLOAT,a.n); }
        if(a.n==1) return b;
        return make_type(K_FLOAT,b.cols);
    }
    if(a.cols) return a;
    if(b.cols) return b;
    r=a; if(b.n>r.n) r.n=b.n; return r;
}

static Value binary(Ctx *c,int minimum) {
    Value left=unary(c);
    for(;;) {
        Token op=peek(c,0); int p=precedence(op); Value right;
        if(!p || p<minimum) return left;
        c->at++; right=binary(c,p+1);
        if(p==10 || p==9) { if(!eq(op,"%") || left.type.kind!=K_FLOAT) unify(c,&left,&right); left.type=arithmetic_result(op,left.type,right.type); }
        else if(p==7 || p==6) { unify(c,&left,&right); left.type=make_type(K_BOOL,1); }
        else if(p<=2) left.type=make_type(K_BOOL,1);
        left.last=right.last>left.last?right.last:left.last;
    }
}

static Value conditional(Ctx *c) {
    Value v=binary(c,1);
    if(at_is(c,"?")) {
        Value a,b; c->at++; a=assignment(c); accept(c,":"); b=assignment(c);
        unify(c,&a,&b); v.type=a.type.kind!=K_UNKNOWN?a.type:b.type; v.last=b.last;
    }
    return v;
}

static Value assignment(Ctx *c) {
    Value left,right; Token op; int before=c->at;
    if(c->depth>=MAX_DEPTH) { left.type=unknown_type; left.first=left.last=c->at; if(c->at<c->count) c->at++; return left; }
    c->depth++;
    left=conditional(c); op=peek(c,0);
    if(eq(op,"=") || eq(op,"+=") || eq(op,"-=") || eq(op,"*=") || eq(op,"/=")) {
        c->at++; right=assignment(c);
        if(left.type.kind==K_FLOAT || left.type.kind==K_UINT) wrap(c,&right,left.type.kind);
        left.last=right.last;
    } else if(eq(op,"%=") || eq(op,"&=") || eq(op,"|=") || eq(op,"^=") || eq(op,"<<=") || eq(op,">>=")) { c->at++; right=assignment(c); left.last=right.last; }
    c->depth--;
    if(c->at==before && c->at<c->count && !at_is(c,";") && !at_is(c,")") && !at_is(c,"}") && !at_is(c,",")) c->at++;
    return left;
}

static Value expression(Ctx *c) {
    Value v=assignment(c);
    while(accept(c,",")) { Value next=assignment(c); v.type=next.type; v.last=next.last; }
    return v;
}

/* ---- declarations and statements ---- */
static int qualifier(Token t) { return in_list(t,"const uniform in out inout attribute varying flat smooth noperspective centroid sample patch highp mediump lowp invariant precise readonly writeonly coherent volatile restrict buffer shared"); }

static void skip_qualifiers(Ctx *c) {
    for(;;) {
        if(at_is(c,"layout") && eq(peek(c,1),"(")) { int depth=0; c->at++; do { if(at_is(c,"(")) depth++; else if(at_is(c,")")) depth--; c->at++; } while(c->at<c->count && depth>0); continue; }
        if(peek(c,0).len && qualifier(peek(c,0))) { c->at++; continue; }
        return;
    }
}
static void array_suffix(Ctx *c,Type *type) {
    while(accept(c,"[")) { if(!at_is(c,"]")) expression(c); accept(c,"]"); type->arr=1; }
}

/* Variables after their type: name [array] [= value] {, ...} ; */
static void declarators(Ctx *c,Type base) {
    for(;;) {
        Token name=peek(c,0); Type type=base;
        if(!name.len || !is_alpha(name.p[0])) break;
        c->at++; array_suffix(c,&type); add_symbol(c,name,type);
        if(accept(c,"=")) {
            if(accept(c,"{")) { int depth=1; while(c->at<c->count && depth) { if(at_is(c,"{")) depth++; else if(at_is(c,"}")) depth--; c->at++; } }
            else { Value v=assignment(c); if(!type.arr && (type.kind==K_FLOAT || type.kind==K_UINT) && !type.cols) wrap(c,&v,type.kind); }
        }
        if(!accept(c,",")) break;
    }
    accept(c,";");
}

/* { type name; ... } of a struct or interface block */
static void members(Ctx *c,int as_globals) {
    while(c->at<c->count && !at_is(c,"}")) {
        Type base=unknown_type; int before=c->at;
        skip_qualifiers(c); type_name(c,peek(c,0),&base); c->at++; array_suffix(c,&base);
        for(;;) {
            Token name=peek(c,0); Type type=base;
            if(!name.len || !is_alpha(name.p[0])) break;
            c->at++; array_suffix(c,&type);
            if(c->nmember<MAX_MEMBERS) { c->member[c->nmember].name=name; c->member[c->nmember].type=type; c->nmember++; }
            if(as_globals) add_symbol(c,name,type);
            if(!accept(c,",")) break;
        }
        accept(c,";");
        if(c->at==before) c->at++;
    }
    accept(c,"}");
}

/* "struct Name {...}" or "uniform Block {...} instance;" */
static void block_or_struct(Ctx *c,Token name) {
    int first=c->nmember, index=-1, instance;
    c->at++; /* '{' */
    { int depth=1,i=c->at; while(i<c->count && depth) { if(eq(c->tok[i],"{")) depth++; else if(eq(c->tok[i],"}")) depth--; i++; } instance=i<c->count && c->tok[i].len && is_alpha(c->tok[i].p[0]); }
    members(c,!instance);
    if(c->nst<MAX_STRUCTS) { index=c->nst++; c->st[index].name=name; c->st[index].first=first; c->st[index].count=c->nmember-first; }
    if(index>=0) { Type type=make_type(K_STRUCT,1); type.ref=(short)index; declarators(c,type); }
}

static void block(Ctx *c);

static void statement(Ctx *c) {
    Type type; Token t=peek(c,0); int before=c->at;
    if(!t.len) return;
    if(eq(t,"{")) { if(c->depth<MAX_DEPTH) { c->depth++; block(c); c->depth--; } else c->at++; return; }
    if(eq(t,"if") || eq(t,"while") || eq(t,"switch")) { c->at++; accept(c,"("); expression(c); accept(c,")"); return; }
    if(eq(t,"for")) {
        c->at++; accept(c,"(");
        statement(c);
        if(!at_is(c,";")) expression(c);
        accept(c,";");
        if(!at_is(c,")")) expression(c);
        accept(c,")"); return;
    }
    if(eq(t,"else") || eq(t,"do")) { c->at++; return; }
    if(eq(t,"case")) { c->at++; expression(c); accept(c,":"); return; }
    if(eq(t,"default")) { c->at++; accept(c,":"); return; }
    if(eq(t,"break") || eq(t,"continue") || eq(t,"discard") || eq(t,";")) { c->at++; accept(c,";"); return; }
    if(eq(t,"precision")) { while(c->at<c->count && !accept(c,";")) c->at++; return; }
    if(eq(t,"return")) {
        c->at++;
        if(!at_is(c,";")) {
            Value v=expression(c); int i;
            /* the innermost function is the last one declared */
            for(i=c->nfn-1;i>=0;i--) { Type ret=c->fn[i].ret; if((ret.kind==K_FLOAT || ret.kind==K_UINT) && !ret.cols && !ret.arr) wrap(c,&v,ret.kind); break; }
        }
        accept(c,";"); return;
    }
    skip_qualifiers(c);
    t=peek(c,0);
    if(eq(t,"struct")) { c->at++; t=peek(c,0); c->at++; if(at_is(c,"{")) block_or_struct(c,t); accept(c,";"); return; }
    if(t.len && type_name(c,t,&type) && peek(c,1).len && (is_alpha(peek(c,1).p[0]) || eq(peek(c,1),"["))) {
        c->at++; array_suffix(c,&type); declarators(c,type); return;
    }
    expression(c); accept(c,";");
    if(c->at==before) c->at++;
}

static void block(Ctx *c) {
    int scope=c->nsym;
    accept(c,"{");
    while(c->at<c->count && !at_is(c,"}")) statement(c);
    accept(c,"}");
    c->nsym=scope;
}

static void global(Ctx *c) {
    Type type; Token t,name; int before=c->at;
    skip_qualifiers(c);
    t=peek(c,0);
    if(!t.len) return;
    if(eq(t,"precision")) { while(c->at<c->count && !accept(c,";")) c->at++; return; }
    if(eq(t,"struct")) { c->at++; name=peek(c,0); c->at++; if(at_is(c,"{")) block_or_struct(c,name); accept(c,";"); return; }
    if(eq(peek(c,1),"{") && is_alpha(t.p[0])) { c->at++; block_or_struct(c,t); accept(c,";"); return; }
    if(type_name(c,t,&type)) {
        c->at++; array_suffix(c,&type);
        name=peek(c,0);
        if(name.len && eq(peek(c,1),"(")) {
            int scope=c->nsym, first=c->nparam, count=0, index=-1;
            c->at+=2;
            while(c->at<c->count && !at_is(c,")")) {
                Type p=unknown_type; Token pname; int here=c->at;
                skip_qualifiers(c);
                if(at_is(c,"void") && eq(peek(c,1),")")) { c->at++; break; }
                type_name(c,peek(c,0),&p); c->at++; array_suffix(c,&p);
                pname=peek(c,0);
                if(pname.len && is_alpha(pname.p[0])) { c->at++; array_suffix(c,&p); add_symbol(c,pname,p); }
                if(c->nparam<MAX_PARAMS) { c->param[c->nparam++]=p; count++; }
                accept(c,",");
                if(c->at==here) c->at++;
            }
            accept(c,")");
            { int i; for(i=0;i<c->nfn;i++) { int k; if(!same(c->fn[i].name,name) || c->fn[i].count!=count) continue; for(k=0;k<count;k++) if(c->param[c->fn[i].first+k].kind!=c->param[first+k].kind || c->param[c->fn[i].first+k].n!=c->param[first+k].n) break; if(k==count) { index=i; break; } } }
            if(c->nfn<MAX_FUNCTIONS) {
                /* a definition moves its prototype to the end so "return" sees it */
                if(index>=0) { memmove(&c->fn[index],&c->fn[index+1],(size_t)(c->nfn-index-1)*sizeof(c->fn[0])); c->nfn--; }
                c->fn[c->nfn].name=name; c->fn[c->nfn].first=first; c->fn[c->nfn].count=count; c->fn[c->nfn].ret=type; c->nfn++;
            }
            if(at_is(c,"{")) block(c); else accept(c,";");
            c->nsym=scope; return;
        }
        declarators(c,type); return;
    }
    accept(c,";");
    if(c->at==before) c->at++;
}

/* ---- tokens ---- */
static void define_macro(Ctx *c,const char *p,const char *end) {
    Token name,value; Type type=unknown_type;
    while(p<end && (*p==' ' || *p=='\t')) p++;
    name.p=p; while(p<end && (is_alpha(*p) || is_digit(*p))) p++; name.len=(int)(p-name.p);
    if(!name.len || (p<end && *p=='(')) return;
    while(p<end && (*p==' ' || *p=='\t')) p++;
    if(p<end && *p=='-') p++;
    value.p=p; while(p<end && (is_alpha(*p) || is_digit(*p) || *p=='.')) p++; value.len=(int)(p-value.p);
    while(p<end && (*p==' ' || *p=='\t' || *p=='\r')) p++;
    if(value.len && p==end && (is_digit(value.p[0]) || value.p[0]=='.')) type=make_type(number_kind(value),1);
    add_symbol(c,name,type);
}

static int tokenize(Ctx *c) {
    static const char *two[]={"<<=",">>=","++","--","<=",">=","==","!=","&&","||","^^","<<",">>","+=","-=","*=","/=","%=","&=","|=","^=",NULL};
    const char *p=c->source; int line_start=1;
    while(*p) {
        const char *start=p; int i,len=0;
        if(*p=='\n') { line_start=1; p++; continue; }
        if(*p==' ' || *p=='\t' || *p=='\r') { p++; continue; }
        if(p[0]=='/' && p[1]=='/') { while(*p && *p!='\n') p++; continue; }
        if(p[0]=='/' && p[1]=='*') { p+=2; while(*p && !(p[0]=='*' && p[1]=='/')) p++; if(*p) p+=2; continue; }
        if(*p=='#' && line_start) {
            const char *end;
            while(*p && *p!='\n') { if(*p=='\\' && p[1]=='\n') p+=2; else p++; }
            end=p; start++; while(*start==' ' || *start=='\t') start++;
            if(end-start>6 && memcmp(start,"define",6)==0) { const char *stop=start+6; while(stop<end && !(stop[0]=='/' && stop[1]=='/')) stop++; define_macro(c,start+6,stop); }
            continue;
        }
        line_start=0;
        if(is_alpha(*p)) { while(is_alpha(*p) || is_digit(*p)) p++; }
        else if(is_digit(*p) || (*p=='.' && is_digit(p[1]))) { int hex=p[0]=='0' && (p[1]=='x' || p[1]=='X'); while(is_alpha(*p) || is_digit(*p) || *p=='.' || (!hex && (*p=='+' || *p=='-') && p>start && (p[-1]=='e' || p[-1]=='E'))) p++; }
        else {
            for(i=0;two[i];i++) { size_t n=strlen(two[i]); if(strncmp(p,two[i],n)==0) { len=(int)n; break; } }
            p+=len?len:1;
        }
        if(c->count>=MAX_TOKENS) return 0;
        c->tok[c->count].p=start; c->tok[c->count].len=(int)(p-start); c->count++;
    }
    return 1;
}

static void builtin_variables(Ctx *c) {
    static const struct { const char *name; unsigned char kind,n; } list[]={
        {"gl_VertexID",K_INT,1},{"gl_InstanceID",K_INT,1},{"gl_PrimitiveID",K_INT,1},{"gl_Position",K_FLOAT,4},{"gl_PointSize",K_FLOAT,1},
        {"gl_FragCoord",K_FLOAT,4},{"gl_FragDepth",K_FLOAT,1},{"gl_PointCoord",K_FLOAT,2},{"gl_FrontFacing",K_BOOL,1}};
    size_t i; for(i=0;i<sizeof(list)/sizeof(list[0]);i++) { Token t; t.p=list[i].name; t.len=(int)strlen(list[i].name); add_symbol(c,t,make_type(list[i].kind,list[i].n)); }
}

/* Position order; at one position closers come first (inner one first), then
 * openers (outer one, recorded later, first). */
static int before(const Edit *a,const Edit *b) {
    if(a->at!=b->at) return a->at<b->at;
    if(a->closing!=b->closing) return a->closing;
    return a->closing?a->order<b->order:a->order>b->order;
}

char *sentrix_explicit_conversions(const char *source) {
    Ctx *c; char *out=NULL; size_t length,extra=0,from=0,to=0; int i;
    if(!source) return NULL;
    length=strlen(source);
    c=(Ctx *)calloc(1,sizeof(*c)); if(!c) return NULL;
    c->source=source; c->tok=(Token *)malloc(MAX_TOKENS*sizeof(Token));
    if(!c->tok) { free(c); return NULL; }
    builtin_variables(c);
    if(tokenize(c)) while(c->at<c->count) global(c);
    if(c->nedit) {
        for(i=1;i<c->nedit;i++) { Edit e=c->edit[i]; int j=i-1; while(j>=0 && before(&e,&c->edit[j])) { c->edit[j+1]=c->edit[j]; j--; } c->edit[j+1]=e; }
        for(i=0;i<c->nedit;i++) extra+=strlen(c->edit[i].text);
        out=(char *)malloc(length+extra+1);
        if(out) {
            for(i=0;i<c->nedit;i++) {
                size_t n=c->edit[i].at-from, m=strlen(c->edit[i].text);
                memcpy(out+to,source+from,n); to+=n; from+=n; memcpy(out+to,c->edit[i].text,m); to+=m;
            }
            memcpy(out+to,source+from,length-from+1);
        }
    }
    free(c->tok); free(c);
    return out;
}
