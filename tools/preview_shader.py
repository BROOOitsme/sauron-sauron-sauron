"""NumPy port of eye_body.fsh + eye_glow.fsh, for previewing the look without launching the game."""
import sys, numpy as np
from PIL import Image
def fract(x): return x-np.floor(x)
def hash2(px,py):
    px=fract(px*123.34); py=fract(py*456.21); d=px*(px+45.32)+py*(py+45.32); px=px+d; py=py+d; return fract(px*py)
def noise(px,py):
    ix,iy=np.floor(px),np.floor(py); fx,fy=px-ix,py-iy; ux,uy=fx*fx*(3-2*fx),fy*fy*(3-2*fy)
    a=hash2(ix,iy);b=hash2(ix+1,iy);c=hash2(ix,iy+1);d=hash2(ix+1,iy+1)
    return (a+(b-a)*ux)+((c+(d-c)*ux)-(a+(b-a)*ux))*uy
def fbm(px,py):
    v=0;a=.5
    for _ in range(5):
        v=v+a*noise(px,py); px,py=1.6*px-1.2*py,1.2*px+1.6*py; a*=.5
    return v
def ss(e0,e1,x): t=np.clip((x-e0)/(e1-e0),0,1); return t*t*(3-2*t)
def mix(a,b,t): return a+(b-a)*t
def body(N,C,t,seed=37.0):
    u=(np.arange(N)+.5)/N; X,Y=np.meshgrid(u,u[::-1]); px=(X-.5)*2; py=(Y-.5)*2
    r=np.hypot(px,py); dx,dy=px/np.maximum(r,1e-4),py/np.maximum(r,1e-4)
    qx,qy=px*2.2+seed,py*2.2+seed
    wx=fbm(qx,qy-t*.35); wy=fbm(qx+5.2+t*.3,qy+1.3)
    flow=fbm(px*3-dx*t*.9+wx*1.6+seed,py*3-dy*t*.9+wy*1.6+seed)
    turb=fbm(px*7-dx*t*1.6+wx*2.5+seed*.7,py*7-dy*t*1.6+wy*2.5+seed*.7)
    s=r*1.5-t*.6; streak=fbm(dx*5+s+seed*1.7,dy*5+s+seed*1.7)
    s3=r*3-t*.8; fine=fbm(dx*14+s3+seed,dy*14+s3+seed)
    fx=px*2.0-np.sign(px)*t*1.2; flare=fbm(fx+seed,py*9+wy*2+seed)
    flare=ss(.38,.7,flare)*ss(.42,0,abs(py)*(1+.8*abs(px)))*ss(.95,.4,abs(px))
    edge=.66+.5*(flow-.5)+.35*(turb-.5)
    b=ss(edge+.3,edge-.28,r); b=np.maximum(b,flare)
    pyn=py/.56; w=.1*np.power(np.maximum(0,1-pyn**2),.6)*(1+.08*(noise(py*8,t*2+seed)-.5))
    pxx=px+.006*np.sin(py*7+t); d=abs(pxx)/np.maximum(w,1e-4)
    pupil=(abs(pyn)<=1)*(1-ss(.8,1.1,d))
    sd=np.hypot(np.maximum(abs(pxx)-w,0),np.maximum(abs(py)-.56,0)*.6); rim=np.exp(-sd*30)
    corona=b*(.66+1.0*(flow-.5)+.8*(turb-.5)+.35*streak)*(1.15-.6*ss(.35,.85,r))
    s2=r*4-t*.4; cr=ss(.55,.75,fbm(dx*9+s2+seed*3.1,dy*9+s2+seed*3.1))
    corona-=cr*.3*b
    iris=.1+2.2*(streak*fine)**2+.25*ss(.55,.8,turb)
    im=1-ss(.1,.36,r)
    heat=corona*(1-im)+iris*im+rim*1.0+flare*.7*(turb+.4)
    heat*=.92+.08*np.sin(t*3+seed)
    C=np.array(C); warm=C[0]*(1-C[2]); H=mix(C,mix(np.array([.92,.95,1.0]),np.array([1.0,.86,.42]),warm),.72); h=heat[...,None]
    col=mix(C*.12,C*.6,ss(.05,.4,h)); col=mix(col,np.minimum(C*1.25,1),ss(.35,.7,h)); col=mix(col,H,ss(.75,1.15,h)); col=mix(col,np.ones(3),ss(1.2,1.6,h))
    al=np.clip(b*1.6,0,1)*ss(0,.25,heat)
    col=mix(col,C*.03,pupil[...,None]); al=np.maximum(al,pupil)
    al*=ss(1,.72,r)
    return np.minimum(col,1),al
def glow(N,C,bright=1.0):
    """Port of eye_glow.fsh: returns additive light (rgb). Quad half = 7 blocks."""
    u=(np.arange(N)+.5)/N; X,Y=np.meshgrid(u,u[::-1]); px=(X-.5)*2; py=(Y-.5)*2; r=np.hypot(px,py)
    window=np.maximum(0,1-r*r)**2
    C=np.array(C); warm=C[0]*(1-C[2]); H=mix(C,mix(np.array([.92,.95,1.0]),np.array([1.0,.86,.42]),warm),.5)
    re=np.hypot(px*.85,py)
    core=np.exp(-(re/.2)**2); bloom=1/(1+(re/.13)**2); tail=1/(1+(re/.38)**2)
    streak=np.exp(-(py/.016)**2)*np.exp(-(px/.5)**2)+.5*np.exp(-(py/.05)**2)*np.exp(-(px/.3)**2)
    I=3.2*core+2.2*bloom+.9*tail+1.6*streak
    I=I*mix(.4,1.0,ss(.12,.32,r))
    pyn=py/.184; w=.033*np.power(np.maximum(0,1-pyn**2),.6)
    pupil=(abs(pyn)<=1)*(1-ss(.7,1.4,abs(px)/np.maximum(w,1e-4)))
    I=I*(1-.92*pupil)*window*bright
    tint=mix(C,H,.35)
    light=1-np.exp(-tint*I[...,None]*1.6)
    light=light+(1-np.exp(-I*.12))[...,None]*H*.35
    return light
def render(C,t,bg=(0.08,0.06,0.07),N=600,bright=1.0):
    G=N; img=np.ones((G,G,3))*np.array(bg)
    B=int(G*2.3/7.0); off=(G-B)//2
    bc,ba=body(B,C,t); sub=img[off:off+B,off:off+B]
    img[off:off+B,off:off+B]=sub*(1-ba[...,None])+bc*ba[...,None]
    img=np.minimum(img+glow(G,C,bright),1.0)          # additive bloom over the eye, clamped like an 8-bit target
    return Image.fromarray((np.clip(img,0,1)*255).astype(np.uint8))
def edge_check(out):
    G=700; light=glow(G,(1,.29,.047))
    Image.fromarray((np.clip(light*8,0,1)*255).astype(np.uint8)).save(out)
    print("max glow on quad border:", float(max(light[0].max(),light[-1].max(),light[:,0].max(),light[:,-1].max())))
if __name__=="__main__":
    if len(sys.argv)>2: edge_check(sys.argv[2])
    out=sys.argv[1]
    cols={"red":(1,.29,.047),"blue":(.157,.337,1),"green":(.118,.824,.29),"black":(.353,.118,.706)}
    tiles=[render(c,4.0) for c in cols.values()]+[render((1,.29,.047),4.0,bg=(.75,.85,1.0))]
    pair=Image.new("RGB",(1400,700)); pair.paste(render((1,.29,.047),9.0,N=700),(0,0))
    pair.paste(render((1,.29,.047),9.0,bg=(.55,.7,.95),N=700),(700,0)); pair.save(out.replace(".png","_red.png"))
    sheet=Image.new("RGB",(512*len(tiles),512))
    for i,t in enumerate(tiles): sheet.paste(t,(i*512,0))
    sheet.save(out); print(out)
