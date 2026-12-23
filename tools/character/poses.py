# every pose is a set of changes to BASE; a clip gives the pose for each frame. exec'd after char.py
def ez(k):k=min(1,max(0,k));return k*k*(3-2*k)
def mixv(a,b,k):
    if isinstance(a,(int,float)) and isinstance(b,(int,float)):return a+(b-a)*k
    if hasattr(a,'__len__') and hasattr(b,'__len__') and len(a)==len(b) and not isinstance(a,str):return tuple(mixv(x,y,k) for x,y in zip(a,b))
    return a if k<.5 else b
def mix(a,b,k):
    A={**BASE,**a};B={**BASE,**b};o={}
    for key in set(A)|set(B):
        x=A.get(key,B.get(key));y=B.get(key,A.get(key));o[key]=x if x is None or y is None else mixv(x,y,k)
    return o
def keys(ks,t):
    """ks: [(time, pose)], eased between"""
    if t<=ks[0][0]:return dict(ks[0][1])
    for (a,p),(b,q) in zip(ks,ks[1:]):
        if t<=b:return mix(p,q,ez((t-a)/(b-a)))
    return dict(ks[-1][1])
def add(p,**k):
    p={**BASE,**p}
    for n,v in k.items():p[n]=tuple(a+b for a,b in zip(p[n],v)) if hasattr(v,'__len__') and not isinstance(v,str) else p[n]+v
    return p
Y=14 # he faces us, turned a little to the picture's right, where the speech bubble is
STAND=dict(yaw=Y,hip=(0,0,.455),fl=(.085,0,0),fr=(-.085,.02,0),smile=.7,head=(2,4,3),grip=(.25,.25),hl=(.2,-.03,-.03),hr=(-.2,-.03,-.03),el=(.7,.6,0),er=(-.7,.6,0))
SIT=dict(yaw=Y-2,hip=(0,.05,.09),lean=3,cross=1,fl=(-.075,-.2,-.012),fr=(.115,-.17,-.012),kl=(1,-.45,.12),kr=(-1,-.45,.12),footl=(60,0,-75),footr=(60,0,75),smile=.75,head=(2,3,2),hl=(.185,-.2,-.005),hr=(-.185,-.2,-.005),el=(.9,.5,0),er=(-.9,.5,0),grip=(.35,.35),pl=(180,0),pr=(180,0))
SLEEP=dict(yaw=4,hip=(.1,.02,.105),roll=-88,pitch=0,lean=8,side=0,head=(8,6,38),blink=1,smile=.45,hl=(-.09,-.15,.21),hr=(-.02,-.17,.1),el=(.4,-1,-.4),er=(-.3,-1,-.6),fl=(.4,-.16,.05),fr=(.44,-.09,.0),kl=(.1,-1,.1),kr=(.1,-1,0),footl=(0,70,0),footr=(0,70,0),grip=(.3,.3),notowel=1)
WAVE=dict(hr=(-.33,-.1,.36),er=(-.8,.2,-.9),pr=(90,0),grip=(.25,0),smile=1,open=.6,head=(-4,5,-7),brow=.8)
OFFER=dict(STAND,hl=(.21,-.28,.12),el=(.8,.2,-.6),grip=(.55,.25),smile=1,open=.45,head=(2,8,-5),brow=.6)
EAR=dict(STAND,hl=(.235,-.05,.36),el=(.9,.1,-.7),pl=(80,0),grip=(.12,.3),head=(3,10,13),smile=.7,brow=1,look=(3,3),lean=5)
SAD=dict(STAND,sad=1,head=(16,0,4),look=(0,-5),lean=5,hl=(.17,-.05,-.05),hr=(-.17,-.05,-.05))
STICK=dict(STAND,lean=5,hr=(-.2,-.17,.0),er=(-.8,.5,0),grip=(.25,.8),fr=(-.085,0,0))
FSTAND=dict(STAND,hl=(.12,-.17,.05),hr=(-.17,-.05,-.04),el=(.9,.2,-.4))
def stick(q):
    g=q['_hr'][2];tube([g+V((.0,.045,.05)),g+V((0,.01,.062)),g+V((0,-.01,.02)),V((g.x-.01,g.y-.02,.0))],[.0105,.0115,.011,.009],'wood')

def tum(k='_hl',tilt=0):
    return lambda q:tumbler(q[k][2]+V((0,0,.02)),V((-sin(R(tilt)),-.15*sin(R(tilt)),cos(R(tilt)))))
def bed(q=None):paai();pillow((-.4,.04,.045))
def walk(k,yaw,base=None,S=.24,lift=.05,stickp=False):
    """one step cycle on the spot, k 0..1"""
    f=V((sin(R(yaw)),-cos(R(yaw)),0));s=V((cos(R(yaw)),sin(R(yaw)),0));o={}
    def foot(p):
        p%=1
        if p<.6:return S*(.5-p/.6),0,(14*(1-p/.08) if p<.08 else -30*ez((p-.42)/.18) if p>.42 else 0)
        u=(p-.6)/.4;return S*(ez(u)-.5),lift*sin(pi*u),-30+44*ez(u)
    P={**STAND,**(base or {})};P['yaw']=yaw
    for n,sd,ph in(('l',.06,0),('r',-.06,.5)):
        x,z,a=foot(k+ph);w=s*sd+f*x;P['f'+n]=(w.x,w.y,z+max(0,-a)*.0011);P['foot'+n]=(-a,0,0);P['k'+n]=(0,-1,0)
    sw=sin(2*pi*k+.6);P['hip']=(0,0,.479+.007*cos(4*pi*k));P['head']=(1+2*cos(4*pi*k),-sin(R(yaw))*12,1.5*sw);P['lean']=P.get('lean',0)+4;P['side']=1.5*sw
    if not stickp:P['hr']=(-.17,-.13*sw-.02,-.01+.03*abs(sw));P['hl']=(.17,.13*sw-.02,-.01+.03*abs(sw))
    else:P['hl']=(.17,.1*sw-.02,-.0)
    return P
UP=dict(STAND,hl=(.235,.0,.45),hr=(-.235,.0,.45),el=(1,.2,-.2),er=(-1,.2,-.2),grip=(.8,.8))
YAWN=dict(UP,blink=1,open=.8,smile=0,head=(-12,0,6),lean=-6)
SITZ=dict(SIT,blink=1,smile=.3,head=(12,0,8))
RUB=dict(SITZ,hr=(-.03,-.16,.40),er=(-.9,-.5,-.6),grip=(.35,.8),head=(4,0,-6))
TALKH=dict(hl=(.2,-.2,.14),el=(.8,.2,-.7),pl=(-60,0),grip=(.1,.25))
SM=dict(smile=.8)
def talkp(b,k,n):
    m=[0,.45,.8,.3,.65,.1,.7,.95,.4,.15,.6,.25][int(k*12)%12];w=sin(2*pi*k)
    return add(dict(b,open=m,smile=.7),head=(2*sin(4*pi*k),4*w,3*sin(2*pi*k+1)),hl=(.02*w,-.02*sin(4*pi*k),.05*sin(4*pi*k)))
def lampat(on):return lambda q=None:agal((.3,-.17,0),on,1.35)
FANP=dict(SIT,hr=(-.25,-.17,.15),er=(-.9,.3,-.7),grip=(.35,.85),head=(-3,4,-4),smile=.8)
def fanx(sw):
    return lambda q:fan(q['_hr'][2],V((-.75+.35*sw,-.2,.8)),V((.4,-.85,.3)))
def b(f):return BOY,f
CLIPS={}
def clip(n,name,who=None):
    def d(f):CLIPS[name]=(n,who or BOY,f);return f
    return d
clip(1,'stand')(lambda k:(STAND,None));clip(1,'sit')(lambda k:(SIT,None));clip(1,'sleep')(lambda k:(SLEEP,bed))
clip(1,'lampoff')(lambda k:(None,lampat(0)));clip(1,'lampon')(lambda k:(None,lampat(1)));clip(1,'bed')(lambda k:(None,bed))
clip(19,'rise')(lambda k:(keys([(0,dict(SLEEP,notowel=0)),(.5,SITZ),(1,STAND)],k),None))
clip(51,'wake')(lambda k:(keys([(0,dict(SLEEP,notowel=0)),(.2,SITZ),(.3,RUB),(.36,add(RUB,hr=(.03,0,.02))),(.42,RUB),(.48,add(RUB,hr=(.03,0,.02))),(.62,dict(STAND,blink=.5)),(.74,YAWN),(.86,add(YAWN,side=8)),(1,STAND)],k),None))
clip(31,'stretch')(lambda k:(keys([(0,STAND),(.3,YAWN),(.5,add(YAWN,side=10)),(.7,add(YAWN,side=-10)),(1,STAND)],k),None))
clip(7,'turnr')(lambda k:(mix(STAND,walk(0,76),ez(.2+.8*k)*.8),None));clip(7,'turnl')(lambda k:(mix(STAND,walk(0,-76),ez(.2+.8*k)*.8),None))
clip(24,'walkr')(lambda k:(walk(k*23/24,76),None));clip(24,'walkl')(lambda k:(walk(k*23/24,-76),None))
clip(16,'fan')(lambda k:((lambda w:(add(FANP,hr=(.06*w,0,.01*w),head=(0,0,2*w)),fanx(w)))(sin(2*pi*k*15/16))))
def ballf(k):
    k=k*27/28;h=abs(cos(pi*k*2));z=.06+(.40-.06)*h*h**.0*(1-(1-h)**2) ;hz=.02+.03*h
    p=dict(STAND,hr=(-.21,-.2,-.02+.07*h),er=(-.9,.4,-.2),pr=(180,0),grip=(.3,.05),head=(12-4*h,8,-6),look=(-4,-6),smile=1,open=.35,lean=6)
    return add(p,hip=(0,0,-.012*(1-h))),lambda q:rubber((q['_hr'][2].x,q['_hr'][2].y-.02,min(z,q['_hr'][2].z-.045)),k*300)
clip(28,'ball')(ballf)
LREACH=dict(SIT,hl=(.25,-.25,.04),el=(.5,.5,.3),lean=14,side=9,head=(10,18,4),look=(4,-5),grip=(.6,.35))
clip(27,'light')(lambda k:(keys([(0,SIT),(.4,LREACH),(.65,LREACH),(1,SIT)],k),None))
clip(23,'stir')(lambda k:(add(SLEEP,head=(5*sin(pi*k),0,-7*sin(pi*k)),lean=6*sin(pi*k),hr=(.0,.02*sin(3*pi*k)*sin(pi*k),.05*sin(pi*k)),open=.45*sin(pi*k),footl=(0,14*sin(2*pi*k),0)),bed))
def wavef(B):return lambda k:(mix(B,add(dict(B,**WAVE),hr=(.05*sin(6*pi*k),0,0)),ez(k*4)*ez((1-k)*4)),None)
clip(27,'wave')(wavef(STAND));clip(27,'wavesit')(wavef(SIT))
clip(13,'up')(lambda k:(mix(SIT,STAND,ez(k)),None))
def dance(k):
    k=k*31/32;a=2*pi*k;w=sin(a);u=abs(sin(2*a))
    return dict(STAND,hip=(.035*w,0,.45-.02*(1-u)),side=-9*w,yaw=Y+16*w,hl=(.24,-.08,.34+.1*w),hr=(-.24,-.08,.34-.1*w),el=(.8,.2,-.7),er=(-.8,.2,-.7),grip=(.1,.1),pl=(60,0),pr=(60,0),head=(-2,-6*w,9*w),smile=1,open=.6,brow=.7,fl=(.09,-.02,.05*max(0,w)),fr=(-.09,.0,.05*max(0,-w))),None
clip(32,'dance')(dance)
clip(13,'offer')(lambda k:(mix(add(STAND,hl=(-.02,-.1,.02)),OFFER,ez(k)),tum()))
SIP=dict(OFFER,hl=(.045,-.235,.35),el=(1,.1,-.5),head=(-14,2,0),blink=1,open=.2,smile=.2,brow=.3)
clip(27,'drink')(lambda k:((lambda p,t:(p,tum(tilt=t)))(keys([(0,OFFER),(.3,SIP),(.75,add(SIP,head=(-8,0,0),hl=(0,0,.015))),(1,dict(OFFER,smile=1,open=.7))],k),62*ez(k/.35)*ez((1-k)/.25))))
def cheer(k):
    j=abs(sin(2*pi*k))*ez((1-k)*5);e=ez(k*5)*ez((1-k)*5)
    p=mix(STAND,dict(UP,hl=(.24,-.05,.46),hr=(-.24,-.05,.46),el=(.9,.3,-.4),er=(-.9,.3,-.4),grip=(.2,.2),smile=1,open=.9,brow=1,head=(-7,4,0)),e);h=.07*j;return add(p,hip=(0,0,h-.02*e*(1-j)),fl=(0,0,h),fr=(0,0,h)),None
clip(27,'cheer')(cheer)
clip(13,'sad')(lambda k:(mix(OFFER,SAD,ez(k)),tum()))
clip(9,'ear')(lambda k:(mix(STAND,EAR,ez(.15+.85*k)),None))
clip(24,'talk')(lambda k:(talkp(dict(STAND,**TALKH),k*23/24,12),None))
clip(17,'shrug')(lambda k:(mix(STAND,dict(STAND,hl=(.27,-.13,.12),hr=(-.27,-.13,.12),el=(.6,.6,-.7),er=(-.6,.6,-.7),pl=(-170,0),pr=(-170,0),grip=(.05,.05),head=(2,0,14),smile=.1,brow=1),ez(k*3)*ez((1-k)*3)),None))
TS=dict(STICK,yaw=-Y,head=(3,-3,-2));AS=dict(FSTAND,yaw=-Y,head=(2,-4,-3))
clip(1,'tstand',THATHA)(lambda k:(TS,stick));clip(24,'ttalk',THATHA)(lambda k:(talkp(dict(TS,**TALKH),k*23/24,12),stick));clip(20,'twalk',THATHA)(lambda k:(walk(k*.95,-74,dict(STICK),S=.17,lift=.03,stickp=True),stick))
clip(1,'astand',AKKA)(lambda k:(AS,None));clip(24,'atalk',AKKA)(lambda k:(talkp(dict(AS,**TALKH),k*23/24,12),None));clip(20,'awalk',AKKA)(lambda k:(walk(k*.95,-74,None,S=.2,lift=.035),None))
