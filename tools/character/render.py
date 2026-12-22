import os,sys;here=os.path.dirname(os.path.abspath(__file__))
exec(open(here+'/people.py').read());exec(open(here+'/poses.py').read())
# run.py out part/parts [clip[:k,k,..] ...]   writes out/clip_NN.png
out=sys.argv[1];pt,pn=map(int,sys.argv[2].split('/'));os.makedirs(out,exist_ok=True);jobs=[]
for a in(sys.argv[3:] or CLIPS):
    n,_,fr=a.partition(':');N=CLIPS[n][0]
    for i in([int(x) for x in fr.split(',')] if fr else range(N)):jobs.append((n,i,N))
for j,(n,i,N) in enumerate(jobs):
    f=f'{out}/{n}_{i:02d}.png'
    if j%pn!=pt or os.path.exists(f):continue
    t=time.time();_,who,fn=CLIPS[n];p,e=fn(i/max(1,N-1));clear();become(who);q=boy(p) if p else {}
    if e:e(q)
    if n in('lampoff','lampon','bed'):pass
    sc.render.filepath=f;bpy.ops.render.render(write_still=True);print('SHOT',n,i,round(time.time()-t,1),flush=True)
