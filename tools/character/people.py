"""Naal's 3D people: the boy, thatha and akka, modelled, posed and lit in Blender entirely from code."""
import bpy,sys,math,os,time
from mathutils import Vector as V, Matrix, Euler, Quaternion
from math import sin,cos,pi,radians as R
SAMPLES=int(os.environ.get('S','40'));RES=int(os.environ.get('RES','512'))

# ---------- scene ----------
bpy.ops.wm.read_factory_settings(use_empty=True)
sc=bpy.context.scene
sc.render.engine='CYCLES';sc.cycles.samples=SAMPLES;sc.cycles.use_denoising=True;sc.cycles.device='CPU'
sc.cycles.max_bounces=5;sc.cycles.use_adaptive_sampling=True;sc.cycles.adaptive_threshold=.03
sc.render.threads_mode='FIXED';sc.render.threads=int(os.environ.get('TH','4'));sc.render.resolution_x=RES;sc.render.resolution_y=RES;sc.render.film_transparent=True
sc.render.image_settings.file_format='PNG';sc.render.image_settings.color_mode='RGBA'
sc.view_settings.view_transform='Standard';sc.render.use_persistent_data=False
W=bpy.data.worlds.new('w');sc.world=W
try:W.use_nodes=True
except Exception:pass
bg=next(n for n in W.node_tree.nodes if n.type=='BACKGROUND');bg.inputs[0].default_value=(.72,.80,1,1);bg.inputs[1].default_value=.55
def light(name,kind,loc,rot,power,size,col):
    d=bpy.data.lights.new(name,kind);d.energy=power;d.color=col
    if kind=='SUN':d.angle=size
    else:d.size=size
    o=bpy.data.objects.new(name,d);o.location=loc;o.rotation_euler=[R(a) for a in rot];sc.collection.objects.link(o);return o
light('key','SUN',(0,0,3),(34,0,40),3.2,R(16),(1,.95,.86))
light('fill','AREA',(-1.8,-2.2,1.4),(65,0,-40),28,2.0,(.85,.9,1))
light('rim','AREA',(1.4,1.6,1.9),(-60,0,140),60,1.0,(1,.93,.8))
cd=bpy.data.cameras.new('c');cd.type='ORTHO';cd.ortho_scale=1.3;cam=bpy.data.objects.new('c',cd);sc.collection.objects.link(cam);sc.camera=cam
CP=V((0,-4,1.175));CT=V((0,0,.555));cam.location=CP;cam.rotation_euler=(CT-CP).to_track_quat('-Z','Y').to_euler()

# ---------- materials ----------
def mat(name,col,rough=.5,sss=0,spec=.4,emit=0,coat=0,sheen=0):
    m=bpy.data.materials.new(name)
    try:m.use_nodes=True
    except Exception:pass
    b=next(n for n in m.node_tree.nodes if n.type=='BSDF_PRINCIPLED')
    h=col.lstrip('#');c=[(int(h[i:i+2],16)/255)**2.2 for i in(0,2,4)]
    I=b.inputs;I['Base Color'].default_value=(*c,1);I['Roughness'].default_value=rough;I['Specular IOR Level'].default_value=spec
    if sss:I['Subsurface Weight'].default_value=sss;I['Subsurface Radius'].default_value=(.05,.018,.01);I['Subsurface Scale'].default_value=.6
    if emit:I['Emission Color'].default_value=(*c,1);I['Emission Strength'].default_value=emit
    if coat:I['Coat Weight'].default_value=coat;I['Coat Roughness'].default_value=.12
    if sheen:I['Sheen Weight'].default_value=sheen
    return m
M=dict(skin=mat('skin','#b9774a',.48,.18),lip=mat('lip','#9a4436',.45,.1),hair=mat('hair','#1b1112',.38,0,.5),white=mat('white','#fbfaf5',.18,0,.5,0,.6),
 iris=mat('iris','#3a1e10',.15,0,.5,0,.8),shine=mat('shine','#ffffff',.2,0,.5,3),mouth=mat('mouth','#5a1418',.6),tongue=mat('tongue','#d8635c',.5,.1),teeth=mat('teeth','#fffdf6',.3),
 shirt=mat('shirt','#12938f',.75,0,.2,0,0,.4),button=mat('button','#fff3d0',.4),veshti=mat('veshti','#f7f0df',.8,0,.2,0,0,.3),gold=mat('gold','#d8941c',.45,0,.5),red=mat('red','#b3231c',.7),
 towel=mat('towel','#f3e9d2',.85,0,.2,0,0,.4),brass=mat('brass','#d9a441',.25,0,.6,0,.3),water=mat('water','#7fd0ef',.08,0,.6,0,.5),ball=mat('ball','#e8452c',.4,0,.5,0,.4),ballb=mat('ballb','#ffd23f',.4,0,.5,0,.4),
 drape=mat('drape','#ffb81a',.6,0,.3,0,0,.4),wood=mat('wood','#6e4020',.5),jas=mat('jas','#fffdf0',.6),leaf=mat('leaf','#d9b866',.7),leafd=mat('leafd','#a8722e',.7),clay=mat('clay','#b5562c',.7),flame=mat('flame','#ffb53a',.5,0,0,9),mat_=mat('mat_','#d8b264',.85),mat2=mat('mat2','#b3372c',.85),pillow=mat('pillow','#e98b2f',.8,0,.2,0,0,.4))
bm=M['brass'].node_tree.nodes;next(n for n in bm if n.type=='BSDF_PRINCIPLED').inputs['Metallic'].default_value=.85
BOY=dict(skin='#b9774a',shirt='#12938f',trim='gold',hair='#1b1112',low='short',lowc='#f7f0df',towel=1,hairs='boy')
THATHA=dict(skin='#a4663d',shirt='#f4ecd9',trim='shirt',hair='#e9e6e2',low='long',lowc='#fbf6ea',towel=1,hairs='thatha',moust=1,specs=1,old=1,ash=1)
AKKA=dict(skin='#b57a50',shirt='#e0246a',trim='gold',hair='#1b1112',low='long',lowc='#6a2aa0',towel=0,drape='#ffb81a',hairs='braid',woman=1)
PAATI=dict(skin='#a56d45',shirt='#f2e6d0',trim='gold',hair='#cfcbd0',low='long',lowc='#8a2a3a',towel=0,drape='#8a2a3a',hairs='bun',woman=1,old=1,specs=0)
CH=BOY
def setc(m,h):
    h=h.lstrip('#');b=next(n for n in M[m].node_tree.nodes if n.type=='BSDF_PRINCIPLED');b.inputs['Base Color'].default_value=(*[(int(h[i:i+2],16)/255)**2.2 for i in(0,2,4)],1)
def become(c):
    global CH
    CH=c
    for m,k in(('skin','skin'),('shirt','shirt'),('hair','hair'),('veshti','lowc')):setc(m,c[k])
    if c.get('drape'):setc('drape',c['drape'])
floor=None
def mkfloor():
    bpy.ops.mesh.primitive_plane_add(size=6,location=(0,0,0));o=bpy.context.object;o.is_shadow_catcher=True;return o
floor=mkfloor()
KEEP=set(o.name for o in sc.objects)

# ---------- shapes ----------
def link(o,m):
    o.data.materials.clear();o.data.materials.append(M[m]);return o
def smooth(o):
    for p in o.data.polygons:p.use_smooth=True
    return o
def ball(c,r,m,rot=None,seg=32):
    bpy.ops.mesh.primitive_uv_sphere_add(segments=seg,ring_count=seg//2,radius=1);o=bpy.context.object
    r=(r,r,r) if not hasattr(r,'__len__') else r;o.matrix_world=Matrix.Translation(V(c))@(rot.to_matrix().to_4x4() if rot else Matrix())@Matrix.Diagonal((*r,1));return link(smooth(o),m)
def tube(pts,rad,m,close=False,flat=None,res=8,caps=True):
    """a smooth tube through pts with a radius at each"""
    cu=bpy.data.curves.new('t','CURVE');cu.dimensions='3D';cu.bevel_depth=1;cu.bevel_resolution=res;cu.resolution_u=8;cu.use_fill_caps=caps
    s=cu.splines.new('BEZIER');s.bezier_points.add(len(pts)-1);s.use_cyclic_u=close
    for b,p,r in zip(s.bezier_points,pts,rad):b.co=V(p);b.radius=r;b.handle_left_type=b.handle_right_type='AUTO'
    o=bpy.data.objects.new('t',cu);sc.collection.objects.link(o);cu.materials.append(M[m]);return o
def limb(pts,rad,m):
    """tube with round ends"""
    tube(pts,rad,m);ball(pts[0],rad[0],m,seg=20);ball(pts[-1],rad[-1],m,seg=20)
def tomesh(o):
    dg=bpy.context.evaluated_depsgraph_get();me=bpy.data.meshes.new_from_object(o.evaluated_get(dg));n=bpy.data.objects.new('m',me);n.matrix_world=o.matrix_world.copy();sc.collection.objects.link(n);bpy.data.objects.remove(o);return n
def blend(objs,m,vox=.012,it=6):
    """melt shapes into one soft cloth-like body"""
    objs=[tomesh(o) for o in objs]
    for o in sc.objects:o.select_set(False)
    for o in objs:o.select_set(True)
    bpy.context.view_layer.objects.active=objs[0];bpy.ops.object.join();o=bpy.context.object
    r=o.modifiers.new('r','REMESH');r.mode='VOXEL';r.voxel_size=vox
    s=o.modifiers.new('s','SMOOTH');s.factor=.6;s.iterations=it
    o=tomesh(o);return link(smooth(o),m)
def cut(o,co,no):
    import bmesh
    b=bmesh.new();b.from_mesh(o.data);iw=o.matrix_world.inverted();bmesh.ops.bisect_plane(b,geom=b.verts[:]+b.edges[:]+b.faces[:],plane_co=iw@V(co),plane_no=(iw.to_3x3()@V(no)).normalized(),clear_outer=True);b.to_mesh(o.data);b.free();return o
def caps(a,b,ra,rb,n=7):
    return [ball(V(a).lerp(V(b),i/(n-1)),ra+(rb-ra)*i/(n-1),'skin',seg=16) for i in range(n)]
def ik(a,b,l1,l2,pole):
    a,b,pole=V(a),V(b),V(pole);d=b-a;L=min(max(d.length,.02),l1+l2-.002);u=d.normalized();x=(l1*l1-l2*l2+L*L)/(2*L);h=math.sqrt(max(0,l1*l1-x*x));w=(pole-u*pole.dot(u));w=w.normalized() if w.length>1e-5 else V((0,-1,0));return a+u*x+w*h,a+u*L

# ---------- the boy ----------
# body space: x to his left (picture right when he faces us), y back, z up. Faces -y.
BASE=dict(hip=(0,0,.47),yaw=0,roll=0,lean=0,side=0,pitch=0,           # pelvis place, body turn, forward lean, sideways lean, lying pitch
 head=(0,0,0),                                                  # nod, turn, tilt (degrees)
 hl=(.235,-.03,.42),hr=(-.235,-.03,.42),el=(.6,.5,-.3),er=(-.6,.5,-.3), # hands in chest space (relative to pelvis), elbows' poles
 fl=(.085,0,0),fr=(-.085,0,0),kl=(.25,-1,0),kr=(-.25,-1,0),footl=(0,0,12),footr=(0,0,-12),notowel=0,   # feet in world, knee poles, toe-out
 blink=0,wink=0,smile=.5,open=0,brow=0,look=(0,0),sad=0,prop=None,cross=0,grip=(0,0),pl=(0,0),pr=(0,0))
HEADR=V((.186,.172,.178))
def headr(d):
    """the head's surface in direction d: full cheeks, a small chin"""
    d=d.normalized();z=d.z;k=1+.07*math.exp(-((z+.35)/.28)**2)*(.45+.55*max(0,-d.y))-.05*max(0,z-.6)-.03*math.exp(-((z+.95)/.25)**2);return V((d.x*HEADR.x*k,d.y*HEADR.y*k,d.z*HEADR.z*k))
def onface(az,el,out=0):
    """a point on the face: az to his left, el up, in degrees"""
    d=V((sin(R(az))*cos(R(el)),-cos(R(az))*cos(R(el)),sin(R(el))));p=headr(d);return p+p.normalized()*out,d
def head(H,p):
    """H: matrix of the head centre"""
    bpy.ops.mesh.primitive_ico_sphere_add(subdivisions=5,radius=1);o=bpy.context.object
    for v in o.data.vertices:v.co=headr(v.co)
    o.matrix_world=H;link(smooth(o),'skin');q=H.to_quaternion();T=lambda v:H@V(v)
    for s in(1,-1):ball(T((s*.186,.012,-.022)),(.024,.036,.047),'skin',q@Euler((0,R(-14*s),R(-18*s))).to_quaternion());ball(T((s*.197,-.006,-.022)),(.012,.02,.029),'lip',q@Euler((0,R(-14*s),R(-18*s))).to_quaternion())
    n,_=onface(0,-9,.004);ball(T(n),(.024,.022,.019),'skin',q)
    # eyes: big, set in the face, looking a little toward p.look
    for s in(1,-1):
        c,d=onface(s*23,5,-.012);fq=q@d.to_track_quat('-Y','Z');b=max(p['blink'],p['wink']*(s==1),0);hgt=.043*(1-.12*p['sad'])
        if b<.8:
            ball(T(c),(.031,.02,hgt*(1-b*.75)),'white',fq)
            lx,ly=p['look'];i,di=onface(s*23-s*2.5+lx,5+ly-b*4,.0025);ball(T(i),(.0235,.0115,.0285*(1-b*.7)),'iris',q@di.to_track_quat('-Y','Z'));
            w,dw=onface(s*23-s*2.5+lx+3,9.5+ly-b*6,.012);ball(T(w),(.0072,.003,.0085*(1-b*.6)),'shine',q@dw.to_track_quat('-Y','Z'),16)
            lid=[onface(s*23+a,5+(13.6*(1-b*.72))*math.sqrt(max(0,1-(a/10.6)**2))+.3,.007)[0] for a in(-10.4,-7,-2.5,2.5,7,10.4)]
        else:lid=[onface(s*23+a,1.5-5*math.sqrt(max(0,1-(a/11)**2)),.004)[0] for a in(-10.4,-7,-2.5,2.5,7,10.4)]
        tube([T(v) for v in lid],[.002,.0042,.005,.005,.0046,.002],'hair',res=4)
        br=[onface(s*(12+k*22),26+p['brow']*4+5*sin(pi*k)*(1-p['sad'])+p['sad']*(8*(1-k)-3),.006)[0] for k in(0,.33,.66,1)]
        tube([T(v) for v in br],[r*(1.35 if CH.get('old') and not CH.get('woman') else .7 if CH.get('woman') else 1) for r in(.0045,.0075,.007,.003)],'hair',res=4)
    # mouth
    sm=p['smile']*(1-p['sad'])-p['sad']*.8;op_=p['open']
    if op_>.08:
        w=(9.5+7.5*max(0,sm))*(1-.12*op_);up=4.5*max(0,sm)*(1-.3*op_);dp=5+15*op_
        top=lambda u:-23.5+up*u*u;bot=lambda u:-23.5+up*u*u-dp*(1-abs(u)**2.6)
        def patch(f0,f1,out,m,uw=1,nu=16,nv=6):
            me=bpy.data.meshes.new('p');vs=[];fs=[]
            for a in range(nu+1):
                u=(a/nu*2-1)*uw
                for k in range(nv+1):e=f0(u)+(f1(u)-f0(u))*k/nv;vs.append(T(onface(u*w,e,out)[0]))
            for a in range(nu):
                for k in range(nv):fs.append((a*(nv+1)+k,(a+1)*(nv+1)+k,(a+1)*(nv+1)+k+1,a*(nv+1)+k+1))
            me.from_pydata(vs,[],fs);o=bpy.data.objects.new('p',me);sc.collection.objects.link(o);me.materials.append(M[m]);smooth(o)
        patch(top,bot,.002,'mouth')
        if op_>.25:patch(lambda u:bot(u)*.55+top(u)*.45-(1-u*u)*dp*.1,lambda u:bot(u)+.4,.0035,'tongue',.72)
        if sm>.1:patch(lambda u:top(u)-.2,lambda u:top(u)*(.72)+bot(u)*.28,.0045,'teeth',.86)
        tube([T(onface(u*w*1.04,top(u)+.2,.003)[0]) for u in(-1,-.6,-.2,.2,.6,1)],[.003,.0036,.0034,.0034,.0036,.003],'lip',res=4)
        tube([T(onface(u*w*1.02,bot(u)-.2,.003)[0]) for u in(-1,-.8,-.45,0,.45,.8,1)],[.003,.0036,.004,.0044,.004,.0036,.003],'lip',res=4)
    else:
        a=15.5+2*sm;pts=[onface(a*k,-28.5+(k*k)*10*sm-2*sm,.0025)[0] for k in(-1,-.6,-.2,.2,.6,1)];tube([T(v) for v in pts],[.0036,.0046,.0052,.0052,.0046,.0036],'lip',res=4)
    # hair: a cap that sits just outside the skull, with a soft side-swept fringe
    bpy.ops.mesh.primitive_ico_sphere_add(subdivisions=5,radius=1);o=bpy.context.object;import bmesh
    bmx=bmesh.new();bmx.from_mesh(o.data)
    def line(v):  # height of the hairline for this direction
        az=math.degrees(math.atan2(v.x,-v.y));a=abs(az);return (.74 if a<40 else .74-(a-40)/40*.8 if a<80 else -.06-.3*min(1,(a-80)/60)) if CH['hairs']=='thatha' else (.62 if a<25 else .62-(a-25)/50*.68 if a<75 else -.06-.34*min(1,(a-75)/60)) if CH.get('woman') else .56 if a<30 else .56-(a-30)/45*.62 if a<75 else -.06-.34*min(1,(a-75)/60)
    rm=[v for v in bmx.verts if v.co.z<line(v.co)-.07+.05*sin(v.co.x*26)*(v.co.y<0)];bmesh.ops.delete(bmx,geom=rm,context='VERTS')
    for v in bmx.verts:
        d=v.co.copy();e=min(1,max(0,(d.z-line(d)+.07)/.22));v.co=headr(d)*(1+.018+.085*math.sqrt(e)*(.75+.35*max(0,d.z)))+V((0,0,.004*sin(d.x*30+d.y*11)))
    bmx.to_mesh(o.data);bmx.free();o.matrix_world=H;link(smooth(o),'hair')
    kind=CH['hairs']
    if CH.get('moust'):
        for q_ in(1,-1):
            g=[onface(q_*a,e,.008)[0] for a,e in((0,-18.5),(6,-19.5),(13,-22),(20,-21))];tube([T(v) for v in g],[.009,.0125,.0095,.002],'hair',res=5)
    if CH.get('ash'):
        for e_ in(20,24.5,29):tube([T(onface(a,e_,.0012)[0]) for a in(-13,-6,0,6,13)],[.0018,.0026,.0026,.0026,.0018],'jas',res=3)
    if CH.get('woman'):
        a,_=onface(0,20,.001);ball(T(a),(.0095,.004,.0095),'red',q,16)
        for q_ in(1,-1):ball(T((q_*.192,-.022,-.07)),(.011,.011,.014),'gold',q,16)
    if CH.get('specs'):
        for q_ in(1,-1):tube([T(onface(q_*23+12.5*cos(a),5+15*sin(a),.022)[0]) for a in[i*pi/8 for i in range(16)]],[.0032]*16,'brass',close=True,res=3);tube([T(onface(q_*35.5,6,.022)[0]),T(onface(q_*62,6,.02)[0]),T((q_*.195,.0,.0))],[.003]*3,'brass',res=3)
        tube([T(onface(a,7,.022)[0]) for a in(-10.5,0,10.5)],[.003]*3,'brass',res=3)
    if kind=='bun' or kind=='braid':
        # combed back from a middle parting
        for q_ in(1,-1):
            for k_ in range(5):
                g=[onface(q_*(2+k_*13),52-k_*9,.016)[0],onface(q_*(22+k_*16),50-k_*10,.022)[0],onface(q_*(60+k_*14),38-k_*9,.02)[0]];tube([T(v) for v in g],[.012,.017,.012],'hair',res=5)
    if kind=='bun':
        ball(T((-.05,.185,-.03)),(.075,.06,.07),'hair',q)
        for i_ in range(9):a=i_/8*pi*1.5-pi*.9;ball(T((-.05+.078*cos(a),.165,-.03+.075*sin(a))),.0135,'jas',seg=12)
    if kind=='braid':
        br_=[T((-.09,.165,-.05)),T((-.18,.1,-.12)),T((-.2,.01,-.2)),T((-.185,-.06,-.3)),T((-.17,-.08,-.41))]
        for i_ in range(17):
            u=i_/16*3.999;k_=int(u);c_=br_[k_].lerp(br_[k_+1],u-k_);ball(c_+V((.008*(1 if i_%2 else -1),0,0)),(.03-.0008*i_,.028-.0008*i_,.026),'hair',seg=16)
        ball(br_[-1]+V((0,0,-.03)),(.018,.018,.03),'red',seg=16)
        for i_ in range(8):a=i_/7*pi*1.2-.4;ball(T((-.06+.075*cos(a+1.6),.15,-.02+.07*sin(a+1.6))),.013,'jas',seg=12)
    if kind=='boy':
     for az,el,l,dx in[(-26,40,.075,-.05),(-12,43,.085,-.055),(3,44,.085,-.05),(17,43,.07,-.035),(29,38,.055,.03)]:
         a,_=onface(az,el+16,.02);b,_=onface(az+dx*160,el+3,.026);c,_=onface(az+dx*330,el-9+abs(dx)*30,.012);tube([T(a),T(b),T(c)],[.02,.018,.003],'hair',res=6)
    if kind=='boy':
     for az,ln,rr in[(-30,.05,.02),(20,.06,.022),(70,.045,.018)]:
         a,_=onface(180,76,.004);a=a+V((sin(R(az))*.012,-.02,0));b=a+V((sin(R(az))*.028,-.012,.03));e_=b+V((sin(R(az))*.04,-.012-ln*.2,.004));tube([T(a),T(b),T(e_)],[rr,rr*.72,.003],'hair',res=6)
def hand(w,dirv,m,side,grip,palm):
    """w wrist, dirv along the forearm; grip 0 open .. 1 fist; palm: turn about the arm"""
    d=dirv.normalized();q=d.to_track_quat('X','Z')@Euler((R(palm),0,0)).to_quaternion();T=lambda x,y,z:w+q@V((x,y,z))
    ball(T(.026,0,0),(.031,.026,.016),'skin',q,20)
    for i,y in enumerate((-.0185,-.0062,.0062,.0185)):
        L=(.03,.036,.034,.027)[i];c=grip*1.5;a=T(.046,y,0);b=a+q@V((L*.6*cos(c*.5),y*.25*(1-grip),-L*.6*sin(c*.5)));e=b+q@V((L*.55*cos(c*1.4),y*.2*(1-grip),-L*.55*sin(c*1.4)));tube([a,b,e],[.0085,.008,.0068],'skin',res=5);ball(e,.0068,'skin',seg=12)
    a=T(.012,side*.02,0);b=T(.03,side*(.04-.008*grip),-.006-.01*grip);e=T(.047,side*(.043-.022*grip),-.008-.016*grip);tube([a,b,e],[.0105,.0095,.0075],'skin',res=5);ball(e,.0075,'skin',seg=12);return T(.05,0,-.024*grip)
def boy(p):
    p={**BASE,**p};RT=Matrix.Rotation(R(p['yaw']),4,'Z');hip=V(p['hip'])
    P=Matrix.Translation(hip)@RT@Matrix.Rotation(R(p.get('roll',0)),4,'Y')@Matrix.Rotation(R(p['pitch']),4,'X')                      # pelvis
    C=P@Matrix.Rotation(R(p['side']),4,'Y')@Matrix.Rotation(R(p['lean']),4,'X')            # chest leans from the pelvis
    t=lambda x,y,z:C@V((x,y,z))
    # shirt
    fem=CH.get('woman');b=[ball(t(0,-.002,z),(rx,ry,.062),'shirt',C.to_quaternion(),24) for z,rx,ry in((-.005,.103,.088),(.03,.102,.088),(.065,.1,.087),(.1,.1,.085),(.135,.102,.081),(.17,.1,.075))]
    shl,shr=t(.1,.004,.205),t(-.1,.004,.205)
    el,hl=ik(shl,t(*p['hl']) if len(p['hl'])==3 else V(p['hl'][:3]),.155,.15,C.to_3x3()@V(p['el']));er,hr=ik(shr,t(*p['hr']) if len(p['hr'])==3 else V(p['hr'][:3]),.155,.15,C.to_3x3()@V(p['er']))
    b+=caps(shl,shl.lerp(el,.66),.05,.05)+caps(shr,shr.lerp(er,.66),.05,.05)
    blend(b,'shirt',.011,8)
    for z in(.05,.1,.15) if not fem else():ball(t(0,-.09+.02*(z-.05),z),(.0075,.004,.0075),'button',C.to_quaternion(),12)
    tube([t(.052*cos(a),-.004+.05*sin(a),.232-.012*(sin(a)<0)*abs(sin(a))) for a in[i*pi/6 for i in range(12)]],[.0135]*12,'shirt',close=True)
    limb([t(0,0,.21),t(0,-.004,.275)],[.042,.04],'skin')
    # arms
    for sh,e,h,s,g,pm in((shl,el,hl,1,p['grip'][0],p['pl']),(shr,er,hr,-1,p['grip'][1],p['pr'])):
        limb([sh,sh.lerp(e,.5),e,e.lerp(h,.5),h],[.036,.034,.03,.028,.022],'skin');g3=hand(h,h-e,'skin',s,g,pm[0]);p['_h'+('l' if s>0 else 'r')]=(h,(h-e).normalized(),g3)
        tube([sh.lerp(e,.70)+((e-sh).normalized().orthogonal().normalized()@Matrix.Rotation(0,3,'X') if 0 else (Quaternion((e-sh).normalized(),a)@(e-sh).normalized().orthogonal().normalized()))*.049 for a in[i*pi/5 for i in range(10)]],[.0055]*10,CH['trim'],close=True,res=4)
    # legs and the folded veshti
    hpl,hpr=P@V((.055,0,-.02)),P@V((-.055,0,-.02));F=[]
    for hp,f,k,s in((hpl,p['fl'],p['kl'],1),(hpr,p['fr'],p['kr'],-1)):
        an=V(f)+V((0,0,.052)) if len(f)==3 else V(f[:3]);kn,an=ik(hp,an,.215,.205,RT.to_3x3()@V(k));F.append((hp,kn,an,s))
    (A,ka,aa,_),(B,kb,ab,_)=F;v=[ball(P@V((0,.0,-.005)),(.108,.092,.07),'veshti',P.to_quaternion())];long_=CH['low']=='long'
    if p['cross']>.5:
        lap=RT.to_quaternion();v+=caps(A,ka,.066,.06,8)+caps(B,kb,.066,.06,8)+[ball(hip+RT.to_3x3()@V((0,-.1,-.018)),(.15,.1,.055),'veshti',lap),ball(hip+RT.to_3x3()@V((0,-.05,0)),(.13,.1,.06),'veshti',lap)]
        blend(v,'veshti',.012,8)
        for k_,h_,s_ in((ka,A,1),(kb,B,-1)):pass
    else:
        if long_:
            ea,eb=aa.lerp(ka,-.02),ab.lerp(kb,-.02);v+=caps(A,ka,.076,.07,7)+caps(ka,ea,.07,.082,8)+caps(B,kb,.076,.07,7)+caps(kb,eb,.07,.082,8)+[ball(A.lerp(B,j/3).lerp(ka.lerp(kb,j/3),k/5),.068,'veshti',seg=14) for j in(1,2) for k in range(1,6)]+[ball(ka.lerp(kb,j/3).lerp(ea.lerp(eb,j/3),k/5),.072,'veshti',seg=14) for j in(1,2) for k in range(1,6)]
            o=blend(v,'veshti',.013,7);mid=(aa+ab)/2;zc=min(aa.z,ab.z)+.004;n=V((0,0,-1));co=V((mid.x,mid.y,max(.05,zc)))
        else:
            v+=caps(A,ka,.074,.078,8)+caps(B,kb,.074,.078,8)+[ball(A.lerp(B,j/3).lerp(ka.lerp(kb,j/3),k/6),.066,'veshti',seg=14) for j in(1,2) for k in range(1,7)]
            o=blend(v,'veshti',.012,7);n=((ka-A).normalized()+(kb-B).normalized()).normalized();co=(ka+kb)/2-n*.012
        cut(o,co,n)
        # gold border: follow the edge the cut left
        import bmesh
        bb=bmesh.new();bb.from_mesh(o.data);es=[e for e in bb.edges if e.is_boundary];loop=[]
        if es:
            e=es[0];st=e.verts[0];cur=e.verts[1];loop=[st.co.copy(),cur.co.copy()];pe=e
            while cur!=st and len(loop)<900:
                nx=[x for x in cur.link_edges if x.is_boundary and x!=pe]
                if not nx:break
                pe=nx[0];cur=pe.other_vert(cur);loop.append(cur.co.copy())
        bb.free();loop=[o.matrix_world@c for c in loop[:-1]]
        if len(loop)>20:
            stp=max(1,len(loop)//26);lp=loop[::stp];lp=[(lp[i-1]+lp[i]*2+lp[(i+1)%len(lp)])/4 for i in range(len(lp))];tube([c-n*.006 for c in lp],[.0085]*len(lp),'gold',close=True,res=5)
            if long_:tube([c-n*.03+(c-co).normalized()*.0015 for c in lp],[.0045]*len(lp),'gold',close=True,res=4)
    tube([P@V((.107*cos(a),.089*sin(a),.028)) for a in[i*pi/8 for i in range(16)]],[.016]*16,'veshti',close=True)
    if not fem:ball(P@V((.02,-.09,.022)),(.03,.02,.026),'veshti',P.to_quaternion())
    for (hp,kn,an,s),yaw in zip(F,(0,0)):
        limb([hp.lerp(kn,.8),kn,kn.lerp(an,.35),kn.lerp(an,.7),an],[.045,.043,.041,.033,.027],'skin')
        foot=p.get('foot'+('l' if s>0 else 'r'));fq=(RT.to_quaternion()@Euler([R(x) for x in foot]).to_quaternion());c=an+fq@V((0,-.032,-.024))
        ball(c,(.034,.062,.026),'skin',fq)
        for i in range(4):ball(c+fq@V((s*(-.021+.0145*i),-.058+.006*i,-.006)),(.0115-.0012*i,.014,.0115-.001*i),'skin',fq,14)
    # towel over his shoulder
    drape=CH.get('drape')
    if (CH['towel'] or drape) and p['notowel']<.5:
        path=[(-.108,-.03,.0),(-.075,-.092,.045),(-.02,-.112,.1),(.04,-.104,.165),(.066,-.06,.236),(.066,.0,.262),(.064,.06,.235),(.05,.105,.15),(.045,.112,.0),(.045,.115,-.12)] if drape else [(.05,-.108,.045),(.055,-.112,.1),(.058,-.1,.17),(.062,-.06,.232),(.064,.0,.257),(.062,.055,.235),(.06,.095,.17),(.056,.108,.09)]
        for k,(dx,mm,r) in enumerate([(0,'towel',.03)]):
            me=bpy.data.meshes.new('tw');vs=[];fs=[]
            fine=[]
            for i in range(len(path)-1):
                for u in range(5):fine.append(V(path[i]).lerp(V(path[i+1]),u/5))
            fine.append(V(path[-1]))
            for _ in range(6):fine=[fine[0]]+[(fine[i-1]+fine[i]*2+fine[i+1])/4 for i in range(1,len(fine)-1)]+[fine[-1]]
            for i,c in enumerate(fine):
                for j in range(9):x=(j/8-.5)*(.095 if drape else .068);vs.append(C@(c+V((x,-.004*cos(j*1.9) if c.y<0 else .004*cos(j*1.9),.006*cos(j*1.7) if abs(c.y)<.05 else 0))))
            for i in range(len(fine)-1):
                for j in range(8):fs.append((i*9+j,i*9+j+1,i*9+j+10,i*9+j+9))
            me.from_pydata(vs,[],fs);o=bpy.data.objects.new('tw',me);sc.collection.objects.link(o);me.materials.append(M['drape' if drape else 'towel']);me.materials.append(M['gold' if drape else 'red']);smooth(o)
            for n_,f in enumerate(me.polygons):
                j=n_%8;i=n_//8;f.material_index=1 if j in(0,7) or i in(1,2,len(fine)-3,len(fine)-4) else 0
            so=o.modifiers.new('s','SOLIDIFY');so.thickness=.012;so.offset=0;su=o.modifiers.new('u','SUBSURF');su.levels=su.render_levels=1
    nd,tn,tl=p['head'];H=Matrix.Translation(t(0,-.008,.425))@C.to_quaternion().to_matrix().to_4x4()@Matrix.Rotation(R(tn),4,'Z')@Matrix.Rotation(R(tl),4,'Y')@Matrix.Rotation(R(nd),4,'X')
    # the head turns from the neck, not from its middle
    nk=t(0,0,.27);H=Matrix.Translation(nk)@H.to_quaternion().to_matrix().to_4x4()@Matrix.Translation(V((0,-.008,.155)));head(H,p);return p
def tumbler(c,up=V((0,0,1)),fill=1):
    q=V(up).normalized().to_track_quat('Z','Y');M4=Matrix.Translation(V(c))@q.to_matrix().to_4x4()
    def lathe(prof,m,n=32):
        me=bpy.data.meshes.new('l');vs=[];fs=[]
        for r,z in prof:
            for i in range(n):a=i/n*2*pi;vs.append(M4@V((r*cos(a),r*sin(a),z)))
        for k in range(len(prof)-1):
            for i in range(n):fs.append((k*n+i,k*n+(i+1)%n,(k+1)*n+(i+1)%n,(k+1)*n+i))
        me.from_pydata(vs,[],fs);o=bpy.data.objects.new('l',me);sc.collection.objects.link(o);me.materials.append(M[m]);return smooth(o)
    lathe([(0,-.045),(.026,-.045),(.029,-.03),(.036,.035),(.042,.047),(.044,.05),(.041,.05),(.034,.035),(.027,-.03),(0,-.035)],'brass')
    if fill:ball(M4@V((0,0,.034)),(.034,.034,.002),'water',q)
def agal(c,lit,k=1):
    c=V(c);v=lambda x,y,z:c+V((x,y,z))*k
    ball(v(0,0,.014),(.05*k,.042*k,.02*k),'clay');tube([v(.03,-.02,.02),v(.056,-.036,.026)],[.018*k,.012*k],'clay');ball(v(0,-.003,.029),(.038*k,.031*k,.005*k),'gold')
    if lit:
        ball(v(.054,-.036,.051),(.0105*k,.0105*k,.02*k),'flame',seg=16);tube([v(.054,-.036,.057),v(.054,-.036,.075),v(.056,-.036,.09)],[.009*k,.0055*k,.0008],'flame',res=4)
        d=bpy.data.lights.new('fl','POINT');d.energy=3.2*lit;d.color=(1,.56,.2);d.shadow_soft_size=.03;o=bpy.data.objects.new('fl',d);o.location=v(.054,-.066,.1);sc.collection.objects.link(o)
def rubber(c,rot):
    c=V(c);q=Euler((R(rot),R(rot*.4),0)).to_quaternion();ball(c,.052,'ball',q)
    tube([c+q@V((.0515*cos(a),.0515*sin(a),0)) for a in[i*pi/8 for i in range(16)]],[.006]*16,'ballb',close=True,res=4)
def fan(c,dirv,face):
    """a palm-leaf hand fan"""
    c=V(c);d=V(dirv).normalized();n=V(face);n=(n-d*n.dot(d)).normalized();s=d.cross(n);tube([c-d*.03,c+d*.09],[.007,.006],'leafd');k=c+d*.075;me=bpy.data.meshes.new('f');vs=[];fs=[];N=22
    for i in range(N+1):
        a=R(-112)+R(224)*i/N;off=n*(.005 if i%2 else -.005)
        for r in(.012,.07,.128):vs.append(k+(d*cos(a)+s*sin(a))*r*(1+.06*cos(a))+off*(r/.128))
    for i in range(N):
        for j in range(2):fs.append((i*3+j,i*3+j+1,(i+1)*3+j+1,(i+1)*3+j))
    me.from_pydata(vs,[],fs);o=bpy.data.objects.new('f',me);sc.collection.objects.link(o);me.materials.append(M['leaf']);so=o.modifiers.new('s','SOLIDIFY');so.thickness=.004
    tube([k+(d*cos(a)+s*sin(a))*.13*(1+.06*cos(a)) for a in[R(-112)+R(224)*i/14 for i in range(15)]],[.0055]*15,'red',res=4)
def paai(w=.6,l=1.12):
    """a woven sleeping mat, long side across the picture"""
    bpy.ops.mesh.primitive_cube_add(size=1,location=(0,.02,.006));o=bpy.context.object;o.scale=(l,w,.012);link(o,'mat_')
    for x in(-.5,-.44,.44,.5):
        bpy.ops.mesh.primitive_cube_add(size=1,location=(x*l,.02,.0075));o=bpy.context.object;o.scale=(.03,w+.002,.0125);link(o,'mat2')
def pillow(c):
    bpy.ops.mesh.primitive_cube_add(size=1,location=c);o=bpy.context.object;o.scale=(.3,.34,.085);s=o.modifiers.new('s','BEVEL');s.width=.45;s.segments=1;s=o.modifiers.new('s2','SUBSURF');s.levels=s.render_levels=3;link(smooth(o),'pillow')
def clear():
    for o in list(sc.objects):
        if o.name not in KEEP:bpy.data.objects.remove(o)
    for col in(bpy.data.meshes,bpy.data.curves,bpy.data.lights):
        for d in list(col):
            if d.users==0:col.remove(d)
