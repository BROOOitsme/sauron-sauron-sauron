"""Offline prototype of the HDR eye pipeline: HDR radiance -> bloom pyramid -> ACES composite.
Mirrors eye_body.fsh / eye_glow.fsh / eye_bloom_*.fsh / eye_hdr_composite.fsh."""
import sys, numpy as np
from PIL import Image
sys.path.insert(0, "tools")
from preview_shader import fbm, noise, ss, mix

def heat_field(N, t, seed=37.0):
    u=(np.arange(N)+.5)/N; X,Y=np.meshgrid(u,u[::-1]); px=(X-.5)*2; py=(Y-.5)*2
    r=np.hypot(px,py); dx,dy=px/np.maximum(r,1e-4),py/np.maximum(r,1e-4)
    qx,qy=px*2.2+seed,py*2.2+seed
    wx=fbm(qx,qy-t*.35); wy=fbm(qx+5.2+t*.3,qy+1.3)
    flow=fbm(px*3-dx*t*.9+wx*1.6+seed,py*3-dy*t*.9+wy*1.6+seed)
    turb=fbm(px*7-dx*t*1.6+wx*2.5+seed*.7,py*7-dy*t*1.6+wy*2.5+seed*.7)
    s=r*1.5-t*.6; streak=fbm(dx*5+s+seed*1.7,dy*5+s+seed*1.7)
    s3=r*3-t*.8; fine=fbm(dx*14+s3+seed,dy*14+s3+seed)
    flare=fbm(px*2.0-np.sign(px)*t*1.2+seed,py*9+wy*2+seed)
    flare=ss(.38,.7,flare)*ss(.42,0,abs(py)*(1+.8*abs(px)))*ss(.95,.4,abs(px))
    edge=.66+.5*(flow-.5)+.35*(turb-.5)
    b=ss(edge+.3,edge-.28,r); b=np.maximum(b,flare)
    pyn=py/.56; w=.1*np.power(np.maximum(0,1-pyn**2),.6)*(1+.08*(noise(py*8,t*2+seed)-.5))
    pxx=px+.006*np.sin(py*7+t); d=abs(pxx)/np.maximum(w,1e-4)
    pupil=(abs(pyn)<=1)*(1-ss(.8,1.1,d))
    sd=np.hypot(np.maximum(abs(pxx)-w,0),np.maximum(abs(py)-.56,0)*.6); rim=np.exp(-sd*30)
    corona=b*(.66+(flow-.5)+.8*(turb-.5)+.35*streak)*(1.15-.6*ss(.35,.85,r))
    s2=r*4-t*.4; cr=ss(.55,.75,fbm(dx*9+s2+seed*3.1,dy*9+s2+seed*3.1)); corona-=cr*.3*b
    iris=.1+2.2*(streak*fine)**2+.25*ss(.55,.8,turb); im=1-ss(.1,.36,r)
    heat=corona*(1-im)+iris*im+rim+flare*.7*(turb+.4)
    heat*=.92+.08*np.sin(t*3+seed)
    return heat,b,pupil,r

def hot_colours(C,amt=.72):
    C=np.array(C); warm=C[0]*(1-C[2]); H=mix(C,mix(np.array([.92,.95,1.0]),np.array([1.0,.86,.42]),warm),amt)
    return C,H

# ---- the bits that become GLSL ----
EXPOSURE=1.0
RADIUS=0.78
BLOOM=0.3
def body_hdr(N,C,t):
    heat,b,pupil,r=heat_field(N,t)
    C,H=hot_colours(C,.5); Cl=C**2.2; Hl=H**2.2
    h=heat[...,None]
    hue=mix(Cl,Hl,ss(.55,1.25,h))
    emission=EXPOSURE*np.exp2(mix(-2.2,2.7,np.clip(heat/1.45,0,1)))[...,None]
    rad=hue*emission
    al=np.clip(b*1.6,0,1)*ss(0,.25,heat)
    rad=rad*(1-pupil[...,None]); al=np.maximum(al,pupil)
    al=al*ss(1,.72,r)
    return rad*al[...,None], al          # premultiplied radiance, coverage

def halo_hdr(N,C,bright=1.0):
    """World-space light scattering around the eye. Quad half = 7 blocks."""
    u=(np.arange(N)+.5)/N; X,Y=np.meshgrid(u,u[::-1]); px=(X-.5)*2; py=(Y-.5)*2; r=np.hypot(px,py)
    window=np.maximum(0,1-r*r)**2
    C,H=hot_colours(C); Cl=C**2.2; Hl=H**2.2
    re=np.hypot(px*.85,py)
    scatter=.55/(1+(re/.16)**2)+.18/(1+(re/.42)**2)
    streak=np.exp(-(py/.014)**2)*np.exp(-(px/.55)**2)*1.6
    I=(scatter+streak)*window*bright
    return mix(Cl,Hl,.3)*I[...,None]

def _down(a):
    h,w=a.shape[0]//2*2,a.shape[1]//2*2; a=a[:h,:w]
    return (a[0::2,0::2]+a[1::2,0::2]+a[0::2,1::2]+a[1::2,1::2])/4

def _tent(a):
    k=np.array([1,2,1],float)/4
    p=np.pad(a,((1,1),(1,1),(0,0)),mode="edge")
    a=k[0]*p[:-2]+k[1]*p[1:-1]+k[2]*p[2:]
    return k[0]*a[:,:-2]+k[1]*a[:,1:-1]+k[2]*a[:,2:]

def _up(a,shape):
    ys=(np.arange(shape[0])+.5)*a.shape[0]/shape[0]-.5; xs=(np.arange(shape[1])+.5)*a.shape[1]/shape[1]-.5
    y0=np.clip(np.floor(ys).astype(int),0,a.shape[0]-1); x0=np.clip(np.floor(xs).astype(int),0,a.shape[1]-1)
    y1=np.clip(y0+1,0,a.shape[0]-1); x1=np.clip(x0+1,0,a.shape[1]-1)
    fy=np.clip(ys-y0,0,1)[:,None,None]; fx=np.clip(xs-x0,0,1)[None,:,None]
    return (a[y0][:,x0]*(1-fy)*(1-fx)+a[y1][:,x0]*fy*(1-fx)+a[y0][:,x1]*(1-fy)*fx+a[y1][:,x1]*fy*fx)

def blur_pyramid(img, levels=6):
    """Same structure as the GPU chain: half-res base, downsample N levels, then tent-upsample
    and add back up the chain. Result is at full res, normalised by level count."""
    mips=[_down(img)]
    for _ in range(levels-1): mips.append(_down(_tent(mips[-1])))
    acc=mips[-1]
    for m in reversed(mips[:-1]):
        acc=m*(1-RADIUS)+_up(_tent(acc),m.shape)*RADIUS   # GPU: blend CONSTANT_ALPHA = RADIUS
    return _up(acc,img.shape)

def aces(x):
    return np.clip((x*(2.51*x+.03))/(x*(2.43*x+.59)+.14),0,1)

def composite(scene_srgb, E, A, B, bloom_strength):
    sl=scene_srgb**2.2
    L=E+B*bloom_strength*(1-0.8*A[...,None])   # bloom doesn't flood the eye itself
    out=sl*(1-A[...,None])+aces(L)
    return np.clip(out,0,1)**(1/2.2)

def render(C,t,bg,N=700,bloom=None,halo=1.0):
    bloom=BLOOM if bloom is None else bloom
    E=np.zeros((N,N,3)); A=np.zeros((N,N))
    E+=halo_hdr(N,C,halo)
    B_=int(N*2.3/7.0); off=(N-B_)//2
    be,ba=body_hdr(B_,C,t)
    sub=E[off:off+B_,off:off+B_]; E[off:off+B_,off:off+B_]=be+sub*(1-ba[...,None])
    A[off:off+B_,off:off+B_]=ba
    B=blur_pyramid(E)
    scene=np.ones((N,N,3))*np.array(bg)
    return Image.fromarray((composite(scene,E,A,B,bloom)*255).astype(np.uint8))

if __name__=="__main__":
    out=sys.argv[1]
    night=(0.07,0.06,0.08); day=(0.55,0.7,0.95)
    tiles=[render((1,.29,.047),9.0,night),render((1,.29,.047),9.0,day),render((.157,.337,1),9.0,night),render((.118,.824,.29),9.0,night)]
    sheet=Image.new("RGB",(700*len(tiles),700))
    for i,tl in enumerate(tiles): sheet.paste(tl,(i*700,0))
    sheet.save(out)
    big=[render((1,.29,.047),9.0,night,N=1400).crop((400,400,1000,1000)),render((.157,.337,1),9.0,night,N=1400).crop((400,400,1000,1000))]
    z=Image.new("RGB",(1200,600)); z.paste(big[0],(0,0)); z.paste(big[1],(600,0)); z.save(out.replace(".png","_zoom.png")); print(out)
