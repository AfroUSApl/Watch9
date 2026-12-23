import math,random
from PIL import Image,ImageDraw,ImageFilter
W,H,S,N=240,294,3,10
def canvas(top,bot):
    g=Image.new('RGB',(1,H))
    for y in range(H):
        t=y/(H-1);g.putpixel((0,y),tuple(round(a+(b-a)*t) for a,b in zip(top,bot)))
    return g.resize((W*S,H*S),Image.BICUBIC)
def el(d,x,y,rx,ry,c):d.ellipse([(x-rx)*S,(y-ry)*S,(x+rx)*S,(y+ry)*S],fill=c)
def po(d,p,c):d.polygon([(x*S,y*S) for x,y in p],fill=c)
def rr(d,a,b,c,e,r,col):d.rounded_rectangle([a*S,b*S,c*S,e*S],r*S,fill=col)
def glow(im,pts,blur):
    l=Image.new('RGB',im.size,0);d=ImageDraw.Draw(l)
    for x,y,r,c in pts:el(d,x,y,r,r,c)
    l=l.resize((W,H)).filter(ImageFilter.GaussianBlur(blur)).resize(im.size)
    from PIL import ImageChops
    return ImageChops.screen(im,l)
def heartpts(x,y,s,rot=0):
    o=[]
    for i in range(60):
        t=i/60*2*math.pi;a=16*math.sin(t)**3;b=-(13*math.cos(t)-5*math.cos(2*t)-2*math.cos(3*t)-math.cos(4*t))
        o.append((x+(a*math.cos(rot)-b*math.sin(rot))*s/16,y+(a*math.sin(rot)+b*math.cos(rot))*s/16))
    return o
def rise(r,k,up=True):                       # evenly spaced, so the last picture leads back to the first
    gap=(H+40)/r['n'];f=(k/N)*gap
    return [((r['o']+i*gap+(-f if up else f))%(H+40))-20 for i in range(r['n'])]

def snow(k):
    im=canvas((14,24,66),(74,98,160));random.seed(4);d=ImageDraw.Draw(im)
    for _ in range(26):
        x,y=random.uniform(4,236),random.uniform(4,140);el(d,x,y,.7,.7,(200,210,240))
    im=glow(im,[(52,58,30,(120,115,80))],14);d=ImageDraw.Draw(im);el(d,52,58,20,20,(255,244,205));pass
    el(d,46,54,4,4,(240,226,180));el(d,58,64,3,3,(240,226,180));el(d,55,48,2,2,(240,226,180))
    el(d,40,300,150,72,(168,186,226));el(d,205,306,140,70,(208,220,246))
    for x,y,s in((22,226,1.0),(222,222,1.15),(196,232,.8)):
        rr(d,x-3*s,y,x+3*s,y+12*s,1,(80,54,44))
        for j,(w,h) in enumerate(((20,24),(16,20),(12,17))):
            yy=y+4-j*13*s;po(d,[(x-w*s,yy),(x+w*s,yy),(x,yy-h*s)],(28,82,74));po(d,[(x-w*s*.45,yy-h*s*.55),(x+w*s*.45,yy-h*s*.55),(x,yy-h*s)],(236,243,255))
    rr(d,82,196,150,250,2,(122,66,48))
    for j in range(5):d.rectangle([82*S,(206+j*10)*S,150*S,(206+j*10)*S+S],fill=(98,50,38))
    rr(d,132,160,143,186,1,(104,60,50));rr(d,130,156,145,162,2,(240,246,255))
    po(d,[(72,200),(160,200),(116,160)],(240,246,255));po(d,[(80,203),(152,203),(116,172)],(222,232,250))
    im=glow(im,[(97,222,11,(170,120,30)),(135,222,11,(170,120,30))],9);d=ImageDraw.Draw(im)
    for x in(90,128):
        rr(d,x,214,x+15,230,1,(255,214,110));d.rectangle([(x+7)*S,214*S,(x+8)*S,230*S],fill=(122,66,48));d.rectangle([x*S,221*S,(x+15)*S,222*S],fill=(122,66,48))
    rr(d,109,222,123,250,2,(84,40,32));el(d,120,237,1,1,(250,210,110))
    for j in range(3):                       # smoke
        p=(j+k/N)/3;c=round(190-60*p);el(d,138+10*math.sin(p*4)+p*10,152-p*46,3+7*p,3+6*p,(c-40,c-28,c+10))
    el(d,116,262,64,16,(236,242,255));random.seed(9)
    for i in range(16):
        x=(i+random.random())*W/16;r={'n':4,'o':random.uniform(0,300)};z=random.choice((1.1,1.6,2.3));ph=random.random()*6.28
        for y in rise(r,k,False):el(d,x+3*math.sin(2*math.pi*k/N+ph),y,z,z,(255,255,255))
    return im
def hearts(k):
    im=canvas((255,196,214),(236,110,160));d=ImageDraw.Draw(im);random.seed(12)
    C=[(255,255,255),(255,84,130),(214,38,96),(255,150,180),(255,222,232)]
    for i in range(10):
        x=8+i*24;s=random.choice((6,8,11,13));r={'n':3,'o':random.uniform(0,300)};ph=random.random()*6.28;c=C[i%5]
        for y in rise(r,k):po(d,heartpts(x+4*math.sin(2*math.pi*k/N+ph),y,s,.25*math.sin(2*math.pi*k/N+ph)),c)
    s=52-6*math.cos(2*math.pi*k/N);po(d,heartpts(120,176,s+5),(255,255,255));po(d,heartpts(120,176,s),(226,34,92));po(d,heartpts(120-s*.36,176-s*.32,s*.2,-.5),(255,150,180));return im
def tree(k):
    im=canvas((10,44,40),(4,18,22));random.seed(3);d=ImageDraw.Draw(im)
    for i in range(26):
        x,y=random.uniform(4,236),random.uniform(4,230);b=.35+.65*(math.sin(2*math.pi*k/N+i)*.5+.5);v=round(210*b);el(d,x,y,1,1,(v,v,round(v*.8)))
    el(d,120,300,170,42,(222,234,242));X=84
    rr(d,X-8,240,X+8,266,2,(92,58,40))
    for w,y0,y1 in((66,248,168),(54,206,128),(40,164,88)):
        po(d,[(X-w,y0),(X+w,y0),(X,y1)],(24,112,66));po(d,[(X,y0),(X+w,y0),(X,y1)],(18,92,56))
        for q in range(5):el(d,X-w+w*2*(q+.5)/5,y0,w/5,5,(24,112,66) if q<3 else (18,92,56))
    L=[(84,112,0),(68,136,1),(98,140,2),(52,160,3),(82,158,4),(112,162,0),(64,182,2),(96,186,1),(122,196,3),(42,202,4),(74,208,0),(104,214,2),(134,240,1),(34,240,2),(60,234,3),(88,240,4),(112,236,0)]
    C=[(255,70,70),(255,205,60),(80,190,255),(255,120,210),(120,255,130)]
    on=[(x,y,8,tuple(v//2 for v in C[c])) for i,(x,y,c) in enumerate(L) if (i*2+k*5//N)%5<3];im=glow(im,on+[(84,82,18,(130,110,30))],7);d=ImageDraw.Draw(im)
    for i,(x,y,c) in enumerate(L):
        o=(i*2+k*5//N)%5<3;el(d,x,y,4.2,4.2,C[c] if o else tuple(v//3 for v in C[c]));el(d,x-1.2,y-1.4,1.1,1.1,(255,255,255) if o else (110,110,110))
    R=17-2*math.cos(2*math.pi*k/N);po(d,[(84+(R if j%2==0 else R*.43)*math.sin(j*math.pi/5),82-(R if j%2==0 else R*.43)*math.cos(j*math.pi/5)) for j in range(10)],(255,216,84))
    for x,w,h,c,b in((172,34,28,(200,42,58),(255,220,130)),(206,24,38,(60,110,200),(255,255,255))):
        rr(d,x-w/2,268-h,x+w/2,268,2,c);d.rectangle([(x-2)*S,(268-h)*S,(x+2)*S,268*S],fill=b);el(d,x-5,266-h,5,3,b);el(d,x+5,266-h,5,3,b)
    return im
def sea(k):
    im=canvas((58,186,214),(8,58,120));d=ImageDraw.Draw(im);a=2*math.pi*k/N
    l=Image.new('L',im.size,0);q=ImageDraw.Draw(l)
    for i,x in enumerate((40,100,170,225)):
        z=6*math.sin(a+i);po(q,[(x-10,-5),(x+12,-5),(x-10+z-30,300),(x-60+z,300)],34)
    im.paste((210,250,255),mask=l.filter(ImageFilter.GaussianBlur(6)));d=ImageDraw.Draw(im)
    el(d,70,310,140,44,(232,206,150));el(d,210,312,100,40,(220,190,132))
    for x,h,c in((18,74,(30,140,100)),(32,52,(44,170,116)),(222,88,(30,140,100)),(206,58,(44,170,116))):
        p=[(x+7*math.sin(a+j*.7)*j/8,276-h*j/8) for j in range(9)];po(d,[(u-4*(1-j/9),v) for j,(u,v) in enumerate(p)]+[(u+4*(1-j/9),v) for j,(u,v) in reversed(list(enumerate(p)))],c)
    def fish(x,y,s,c,c2,f):
        t=5*math.sin(a*1+f);po(d,[(x-s*.8,y),(x-s*1.7,y-s*.65+t),(x-s*1.4,y+t*.4),(x-s*1.7,y+s*.65+t)],c2);po(d,[(x-s*.3,y-s*.5),(x+s*.3,y-s*.5),(x-s*.2,y-s*1.0)],c2)
        el(d,x,y,s,s*.66,c)
        for o in(-.35,.2):po(d,[(x+s*o-s*.09,y-s*.6),(x+s*o+s*.09,y-s*.6),(x+s*o+s*.09,y+s*.6),(x+s*o-s*.09,y+s*.6)],(255,255,255))
        el(d,x+s*.58,y-s*.14,s*.17,s*.17,(255,255,255));el(d,x+s*.62,y-s*.14,s*.09,s*.09,(20,20,30));po(d,[(x-s*.1,y+s*.1),(x+s*.15,y+s*.2),(x-s*.25,y+s*.42+t*.3)],c2)
    fish(112+5*math.sin(a),164+4*math.cos(a),36,(255,138,40),(238,98,24),0);fish(176+4*math.cos(a),226+3*math.sin(a),17,(255,208,64),(240,168,30),2);fish(56-4*math.cos(a),104+3*math.sin(a),13,(250,120,170),(222,76,136),4)
    random.seed(6)
    for i,x in enumerate((30,150,160,205,88)):
        r={'n':3,'o':random.uniform(0,300)};z=(3,4,2.4,3.4,2.6)[i]
        for y in rise(r,k):
            u=x+3*math.sin(a+i);el(d,u,y,z,z,(214,246,255));el(d,u,y,z-.9,z-.9,(96,190,222));el(d,u-z*.3,y-z*.35,z*.25,z*.25,(255,255,255))
    return im
def fire(k):
    im=canvas((8,8,34),(40,22,72));random.seed(8);d=ImageDraw.Draw(im)
    for _ in range(40):x,y=random.uniform(0,W),random.uniform(0,200);el(d,x,y,.6,.6,(150,150,190))
    B=[(70,132,58,(255,196,70),0),(178,150,50,(255,90,150),2),(118,196,40,(90,210,255),4),(40,206,30,(150,255,140),3)];P=[]
    for x,y,R,c,o in B:
        p=((k/N+o/5)%1)*N/(N-1);n=18
        for ring,f in((1,1),(.62,.8)):
            for j in range(n):
                t=j/n*2*math.pi+ring;r=R*ring*(1-(1-p)**2.2)+2;fade=(1-p*.72)*f
                for tail in range(4):
                    q=max(0,r-tail*4*(1-p*.5));P.append((x+q*math.cos(t),y+q*math.sin(t)+10*p*p,(2.1-.4*tail)*(1-p*.35),tuple(int(v*fade*(1-tail*.22)) for v in c)))
    im=glow(im,[(x,y,r*2.4,tuple(v//2 for v in c)) for x,y,r,c in P],4);d=ImageDraw.Draw(im)
    for x,y,r,c in P:el(d,x,y,r,r,c)
    random.seed(21);x=0
    while x<W:
        w=random.randint(16,30);h=random.randint(26,64);d.rectangle([x*S,(H-h)*S,(x+w)*S,H*S],fill=(12,10,26))
        for a in range(x+4,x+w-4,6):
            for b in range(H-h+6,H-4,8):
                if random.random()<.45:d.rectangle([a*S,b*S,(a+3)*S,(b+4)*S],fill=(255,206,110))
        x+=w
    return im
def fly(k):
    im=canvas((186,226,255),(255,238,214));d=ImageDraw.Draw(im);a=2*math.pi*k/N
    el(d,50,304,150,62,(150,206,120));el(d,210,312,130,60,(126,188,104))
    for i,(x,h,c) in enumerate(((26,60,(255,120,160)),(58,40,(255,190,70)),(98,54,(180,130,240)),(196,58,(255,120,160)),(224,38,(255,255,255)),(160,36,(255,150,90)))):
        s=2.5*math.sin(a+i);y=276-h;po(d,[(x-1.2,280),(x+1.2,280),(x+s+1,y),(x+s-1,y)],(70,140,70));el(d,x+7,264,8,3,(80,156,80))
        for j in range(6):t=j*math.pi/3;el(d,x+s+8*math.cos(t),y+8*math.sin(t),5.6,5.6,c)
        el(d,x+s,y,5,5,(255,214,80) if c!=(255,190,70) else (190,96,40))
    f=.66+.34*math.cos(a);X,Y=118,150+5*math.sin(a)
    for sgn in(-1,1):
        def m(p):return [(X+sgn*u*f,Y+v) for u,v in p]
        def wing(cx,cy,rx,ry,rot,c):po(d,m([(cx+rx*math.cos(t)*math.cos(rot)-ry*math.sin(t)*math.sin(rot),cy+rx*math.cos(t)*math.sin(rot)+ry*math.sin(t)*math.cos(rot)) for t in [q/40*2*math.pi for q in range(40)]]),c)
        wing(32,-24,34,23,-.62,(64,44,120));wing(32,-24,29,18,-.62,(140,92,226));wing(38,-29,15,9,-.62,(206,176,255))
        wing(25,20,24,18,.72,(64,44,120));wing(25,20,19,13,.72,(255,120,176));wing(29,24,9,6,.72,(255,206,226))
        for j in range(12):t=j/11;el(d,X+sgn*(2+12*t),Y-24-20*t**.6,1,1,(50,36,80))
        el(d,X+sgn*14,Y-45,2.2,2.2,(50,36,80))
    el(d,X,Y,4,26,(50,36,80));el(d,X,Y-25,5,5,(50,36,80));return im
F={'Snowy cottage':snow,'Hearts':hearts,'Christmas tree':tree,'Under the sea':sea,'Fireworks':fire,'Butterfly':fly}
if __name__=='__main__':
    import os
    os.makedirs('out',exist_ok=True);sh=Image.new('RGB',(N*100+10,6*126),(244,245,243))
    for r,(n,f) in enumerate(F.items()):
        for k in range(N):
            im=f(k).resize((W,H),Image.LANCZOS);im.save(f'out/{n}.{k}.jpg',quality=90,subsampling=0);sh.paste(im.resize((97,119)),(5+k*100,3+r*126))
    sh.save('sheet.png');print(sum(os.path.getsize('out/'+x) for x in os.listdir('out')))
