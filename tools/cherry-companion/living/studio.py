"""Living Cherry 3D pre-render for the lightweight motion study. Blender 4.3."""
import sys
from pathlib import Path
from math import sin, cos, pi, exp, sqrt
import bpy
from mathutils import Vector

args = sys.argv[sys.argv.index("--")+1:]
out = Path(args[0])
out.mkdir(parents=True, exist_ok=True)
resolution = int(args[1]) if len(args)>1 else 460
samples = int(args[2]) if len(args)>2 else 8
mode = args[3] if len(args)>3 else "proof"

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.engine = 'CYCLES'
scene.cycles.samples = samples
scene.cycles.use_denoising = False
scene.cycles.max_bounces = 4
scene.cycles.seed = 17
scene.render.film_transparent = True
scene.render.resolution_x = scene.render.resolution_y = resolution
scene.render.resolution_percentage = 100
scene.render.image_settings.file_format = 'PNG'
scene.render.image_settings.color_mode = 'RGBA'
scene.view_settings.view_transform = 'AgX'
scene.world = bpy.data.worlds.new("Studio")
scene.world.color = (.184,.13,.125)
scene.render.use_persistent_data = True
cam = bpy.data.cameras.new("Portrait")
cam.type = 'ORTHO'
cam.ortho_scale = 10
camera = bpy.data.objects.new(cam.name, cam)
scene.collection.objects.link(camera)
camera.location = (0,0,25)
scene.camera = camera

def pos(x,y,z):
    return Vector(((x-50)/10, (50-y)/10, z/10))

def material(name, rgb, rough=.3, metal=0, coat=.0, glow=0):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    n = m.node_tree.nodes.get("Principled BSDF")
    for key,val in {'Base Color':(*rgb,1),'Roughness':rough,'Metallic':metal,
                    'Coat Weight':coat,'Coat Roughness':.095,
                    'Emission Color':(*rgb,1),'Emission Strength':glow}.items():
        n.inputs[key].default_value=val
    return m

layer="stem"
parts={}
def register(obj,m):
    obj.data.materials.append(m)
    parts[obj]=layer
    return obj

def grid(name,m,fn,across=100,along=56,loop=True,flip=False):
    vs=[]; faces=[]
    size=across if loop else across+1
    for i in range(along+1):
        for j in range(size):
            vs.append(pos(*fn(j/across,i/along)))
            if i:
                if not loop and j==across: continue
                a=(i-1)*size+j
                b=(i-1)*size+(j+1)%size
                f=(a,b,b+size,a+size)
                faces.append(f[::-1] if flip else f)
    mesh=bpy.data.meshes.new(name)
    mesh.from_pydata(vs,[],faces)
    for f in mesh.polygons: f.use_smooth=True
    obj=bpy.data.objects.new(name,mesh)
    scene.collection.objects.link(obj)
    return register(obj,m)

def stroke(name,m,pts,width,circular=False):
    cr=bpy.data.curves.new(name,"CURVE")
    cr.dimensions="3D"
    cr.bevel_depth=width/10
    cr.bevel_resolution=4
    cr.resolution_u=14
    cr.use_fill_caps=True
    spline=cr.splines.new('BEZIER')
    spline.bezier_points.add(len(pts)-1)
    for p,v in zip(spline.bezier_points,pts):
        p.co=pos(*v[:3])
        p.handle_left_type=p.handle_right_type='AUTO'
        p.radius=v[3] if len(v)>3 else 1
    spline.use_cyclic_u=circular
    obj=bpy.data.objects.new(name,cr)
    scene.collection.objects.link(obj)
    return register(obj,m)

def dot(name,m,loc,r):
    bpy.ops.mesh.primitive_uv_sphere_add(segments=32,ring_count=16,radius=r/10,location=pos(*loc))
    obj=bpy.context.object
    obj.name=name
    for p in obj.data.polygons:p.use_smooth=True
    return register(obj,m)

def light(name,loc,power,color,w,h,aim=(44,49,0),angle=0,shape='RECTANGLE'):
    source=bpy.data.lights.new(name,'AREA')
    source.shape=shape
    source.energy=power
    source.size=w
    if shape in ['RECTANGLE','ELLIPSE']:source.size_y=h
    source.color=color
    obj=bpy.data.objects.new(name,source)
    scene.collection.objects.link(obj)
    obj.location=pos(*loc)
    obj.rotation_euler=(pos(*aim)-obj.location).to_track_quat('-Z','Y').to_euler()
    obj.rotation_euler.rotate_axis('Z',angle)

scene.cycles.sample_clamp_indirect=3
scene.view_settings.look='AgX - Medium High Contrast'
scene.view_settings.exposure=-.08
red=material("Glazed Morello",(.343,.0009,.009),.114,.38,.62)
glass=material("Obsidian",(.004,.005,.008),.065,.71,.23)
shadow=material("Garnet seam",(.05,.002,.002),.19,.4)
metal=material("Champagne titanium",(.67,.412,.28),.21,.94,.08)
bronze=material("Inset",(.225,.116,.071),.26,.8)
lightbar=material("Apricot light",(1,.36,.135),.24,.35,.05,3.8)
vent=material("Speaker",(.003,.0001,.0001),.63)
green=material("Orchard",(.067,.165,.008),.355,.05,.19)
mid=material("Petiole",(.28,.26,.041),.39,.07)
vein=material("Lateral",(.102,.172,.02),.38,.06)
pink=material("Blush",(.91,.42,.46),.335,.09,.14)
rose=material("Blossom",(.88,.27,.33),.36,.07,.12)
saffron=material("Stamen",(1,.47,.038),.31,.19,.15)
def fruit(x,y,z,r,h):
    def surface(u,v):
        a=u*pi*2; b=pi*(.0001+.9998*v); t=cos(b); radius=sin(b)
        dx=cos(a)*radius*(1+.108*t)*(1+.015*cos(3*a))
        dz=sin(a)*radius*(1+.105*t)*.96
        dy=-t+.229*exp(-13*radius**2)*max(0,t)-.039*exp(-18*radius**2)*max(0,-t)-.146*dx*dx*t
        tilt=.405
        return x+r*dx,y+h*(dy*cos(tilt)+dz*sin(tilt)),z+r*(-dy*sin(tilt)+dz*cos(tilt))
    grid("Glazed shell",red,surface,224,128,flip=True)
layer="small"
fruit(76.4,60.6,-23,18.85,19.38)
layer="main"
fruit(39,60,0,31.15,30.5)
def face(x,y):
    return 39+x,60+y,33.86-.01445*x*x-.017*y*y-.038*y
def visor(u,v):
    a=2*pi*u
    def sq(k):return (1 if k>0 else -1)*abs(k)**.72
    x,y,z=face(25*sq(cos(a))*v,15.2*sq(sin(a))*v)
    return x,y,z-.56*v**10
grid("Domed display",glass,visor,224,70)
for m,t,w in [(shadow,1.024,.8),(metal,1.005,.48),(bronze,.992,.18)]:
    stroke('Inlay',m,[visor(j/120,t) for j in range(120)],w,True)
def edge(i):
    x,y,z=visor(.037+.426*i/72,1.005)
    return x,y,z+.62
stroke('Warm edge',lightbar,[(*edge(i),sin(pi*i/72)**.45) for i in range(73)],.153)
for j in range(2):
    for i in range(5-j):
        x=(i-2+j*.5)*1.89;y=80.6+1.33*j
        def port(u,v):
            xx=x+.46*cos(2*pi*u)*v;yy=y+.422*sin(2*pi*u)*v
            return (39+xx,yy,23.14-(yy-80.6)*.98-.019*xx**2)
        grid('Acoustic',vent,port,24,4).visible_glossy=False
layer='stem'
stroke("Bridge",metal,[(36.6,36,10,1.1),(38,30,10),(47,19,6),(59,14,1),(70.6,23,-5),(76.5,36,-12),(76.5,45,-16,1.12)],1.23)
def ellipse(name,m,loc,r,scale):
    dot(name,m,loc,r)
    bpy.context.object.scale=scale
for x,y,z,r in [(36.65,36.6,10,4.46),(76.45,45.65,-16,3.6)]:
    ellipse('Seat',bronze,(x,y+.3,z),r,(1,.34,.98))
    ellipse('Seat',metal,(x,y,z),r*.96,(1,.4,.96))
for r,m,z in [(3.13,metal,1.4),(2.48,shadow,2.99),(2.37,bronze,3.23),(.31,metal,3.92)]:
    ellipse('Hinge',m,(59,14,z),r,(1,1,.34))
stroke("Branch",mid,[(59,14,2),(50,11,3),(47,10.5,3)],.58)
layer='leaf'
def blade(u,v):
    q=u*2-1;w=7.46*sin(pi*v)**.81*(1.16-.27*v)
    return (50.6-40.8*v-.16*q*w,11.2+8*v-4.5*sin(pi*v)+q*w,
        3+3.81*sin(pi*v)+v+.34*q*w-.237*abs(q)*w+.11*cos(q*7+v*6)*sin(pi*v))
grid('Leaf',green,blade,80,88,False,True)
stroke("Rib",mid,[(*blade(.5,i/22),1-i*.044) for i in range(23)],.25)
for side in [-1,1]:
    for i in range(9):
        t=.037+i*.092
        stroke("Vein",vein,[(*blade(.5+side*.46*(j/8),t+.162*(j/8)**1.38),1-j/9) for j in range(9)],.124)
layer='bloom'
def flower(x,y,z,r,offset):
    for i in range(5):
        a=offset+i*2*pi/5
        def petal(u,v):
            s=u*2*pi
            q=(v*.49*cos(s))
            p=(.545+v*.46*sin(s))*(1-.108*exp(-90*q*q)*max(0,sin(s)))
            return (x+r*(p*cos(a)-q*sin(a)),y+r*(q*cos(a)+p*sin(a)),
                    z+r*(.28*p+.85*q*q+.058*sin(2*s)*v+.12*cos(a)*q))
        grid("Petal",pink if i%2==0 else rose,petal,60,18)
    dot("Bud",rose,(x,y,z+.29*r),.244*r)
    for i in range(8):
        a=i*pi/4
        dot("Pollen",saffron,(x+.218*r*cos(a),y+.218*r*sin(a),z+.445*r),.068*r)
    dot("Heart",saffron,(x,y,z+.53*r),.104*r)

flower(67.1,17.1,4.8,4.85,-1.34)
# Segmented softboxes and a rim emulate tall studio windows.
def window(origin,aim,w,h,power,color,angle):
    o=pos(*origin);rot=(pos(*aim)-o).to_track_quat('-Z','Y').to_euler()
    rot.rotate_axis('Z',angle)
    for i in [-1,1]:
        for j in [-1,1]:
            light("Pane",origin,power,color,w*.439,h*.439,aim,angle)
            pane=scene.objects[-1]
            pane.location=o+rot.to_matrix()@Vector((w*.25*i,h*.25*j,0))
window((-74,-87,29),(37,54,2),9.5,7.9,395,(.95,.97,1),.13)
window((162,-5,24),(57,55,-5),5.5,8,288,(.83,.899,1),-.03)
light('Hair',(-34,4,-78),1650,(1,.64,.38),8,1.3,angle=.36)
light('Rim',(125,0,-82),1360,(1,.82,.61),3.8,7)
light('Skylight',(22,-93,-27),820,(1,.86,.754),9,9)
light('Bounce',(44,140,-60),16,(1,.33,.15),14,3)
light('Red',(-70,79,-20),478,(1,.194,.12),2,11)
light('Soft',(50,80,146),85,(1,.75,.58),14,8)
for m in (red,glass):m.node_tree.nodes.get('Principled BSDF').inputs['Coat Roughness'].default_value=.048
light('Box',(-125,45,37),134,(.91,.91,1),3.3,9)
light('Strip',(62,125,60),8,(1,.55,.34),12,.48)
def render(name):
    scene.render.filepath=str(out/name)
    bpy.ops.render.render(write_still=True)
if mode=='proof':
    render('proof.png')
elif mode=='parts':
    # Camera-space crop boxes in stage units. The body hides the far cherry.
    crops={'main':(6,27,73,92),'small':(55,38,98,83),'stem':(30,9,82,49),
           'leaf':(7,0,53,22),'bloom':(60,10,74,24)}
    assert resolution%100==0
    scene.render.use_border=True
    scene.render.use_crop_to_border=True
    scene.render.image_settings.file_format='WEBP'
    scene.render.image_settings.quality=97
    for name,(l,t,r,b) in crops.items():
        for obj,group in parts.items():
            obj.visible_camera=group==name
        scene.render.border_min_x=(l+.001)/100
        scene.render.border_max_x=(r+.001)/100
        scene.render.border_min_y=(100-b+.001)/100
        scene.render.border_max_y=min(1,(100-t+.001)/100)
        render(name+'.webp')
