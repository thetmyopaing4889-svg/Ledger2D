"""Build Cherry's transparent material layers. Blender 4.3, Cycles, orthographic 100-unit stage.
blender -b -t 8 --factory-startup --python-exit-code 1 -P tools/cherry-companion/render.py -- /tmp/cherry 800 192 layers
"""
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
scene.cycles.max_bounces = 5
scene.cycles.seed = 17
scene.render.film_transparent = True
scene.render.resolution_x = scene.render.resolution_y = resolution
scene.render.resolution_percentage = 100
scene.render.image_settings.file_format = 'PNG'
scene.render.image_settings.color_mode = 'RGBA'
scene.view_settings.view_transform = 'Khronos PBR Neutral'
scene.world = bpy.data.worlds.new("Studio")
scene.world.color = (.11,.10,.14)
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

skins = [material("Morello",(.345,.001,.018),.19,.26,.44),
         material("Ruby",(.36,.002,.009),.23,.24,.59)]
glass=material("Smoked glass",(.008,.006,.022),.255,.49,.16)
lip=material("Anodized garnet",(.22,.008,.023),.185,.62,.25)
gold=material("Rose gold",(.86,.32,.13),.235,.72,.15)
twig=material("Stem",(.125,.105,.011),.34,.22,.18)
green=material("Jade",(.017,.189,.023),.315,.14,.23)
mid=material("Spine",(.19,.39,.038),.32,.14,.22)
vein=material("Vein",(.114,.362,.036),.29,.14,.27)
rose=material("Petals",(.94,.175,.328),.36,.06,.2)
pink=material("Silk",(.97,.42,.55),.41,.08,.13)
saffron=material("Stamen",(1,.48,.028),.28,.23,.23,.25)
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

def cherry(index,x,y,z,r,h,tilt):
    def fruit(u,v):
        a=2*pi*u; b=pi*(.00001+.99998*v)
        rim=sin(b); t=cos(b)
        dx=cos(a)*rim*(1+.125*t)*(1+.02*cos(3*a))
        dz=sin(a)*rim*(1+.12*t)*.96
        dy=-t+.27*exp(-13*(rim**2))*max(0,t)-.042*exp(-18*(rim**2))*max(0,-t)
        dy-=.118*dx**2*t
        angle=.46 if index else .41
        dy,dz=dy*cos(angle)+dz*sin(angle),-dy*sin(angle)+dz*cos(angle)
        return x+r*(dx+tilt*dy),y+h*dy,z+r*dz
    grid("Fruit",skins[index],fruit,192,112,flip=True)

layer="small"
cherry(1,76,57,-23,20.3,19.5,-.08)
layer="stem"
stroke("Left",twig,[(36,43,10),(36.3,33,11),(41.2,23,9),(55.6,11,1),(60.7,6.6,0,.85)],1.62)
stroke("Right",twig,[(77,45,-16),(77,34,-14),(68,20,-9),(58,9.6,.3)],1.37)
dot("Cut",twig,(60.6,6.6,0),1.33)
layer="main"
cherry(0,36.9,62.7,0,32.2,31.55,.035)

# A continuous superelliptical visor follows the front hemisphere.
def visor(u,v):
    a=u*2*pi
    def signed(f): return (1 if f>=0 else -1)*abs(f)**.744
    x=25.65*signed(cos(a))*v; y=16.6*signed(sin(a))*v
    return 36.25+x,63.5+y,34.9-.014*x*x-.020*y*y-.042*y-.48*v**8
grid("Visor",glass,visor,160,50)
def bezel(name,m,at,r):
    stroke(name,m,[visor(i/72,at) for i in range(72)],r,True)
bezel("Gasket",lip,1.024,.92)
bezel("Edge",gold,.996,.38)

layer="leaf"
def blade(u,v):
    q=u*2-1
    w=8.0*sin(pi*v)**.82*(1.15-.32*v)
    return (56.5-41*v+.08*q*w,13.1+4.2*v-2.8*sin(pi*v)+q*w,
            2+5.6*sin(pi*v)+3*v+.19*q*w-.28*abs(q)*w+ .094*cos(q*7+v*6)*sin(pi*v))
grid("Leaf",green,blade,70,70,False,True)
stroke("Midrib",mid,[(*blade(.5,i/20),1-i*.046) for i in range(21)],.385)
for side in [-1,1]:
    for i in range(6):
        t=.055+i*.119
        stroke("Side vein",vein,[(*blade(.5+side*.43*(j/7),t+.194*(j/7)**1.45),1-j/8) for j in range(8)],.242)
layer="bloom"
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
flower(59.6,14.7,6.1,8.9,-1.3)
flower(69.1,19.6,4.8,4.4,-.3)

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

light("Topbox",(-38,-49,50),1510,(1,.95,.95),7.1,4.0,angle=.23,shape='ELLIPSE')
light("High strip",(17,-26,12),345,(1,.82,.74),6,.42,angle=-.31)
light("Rim",(134,24,-48),2350,(1,.48,.64),2.3,9,angle=.05)
light("Sidebox",(-85,66,-22),1660,(1,.19,.38),3.1,8.7)
light("Bounce",(63,145,-32),840,(1,.19,.31),9.1,1.3)
light("Softbox",(155,15,75),490,(.73,.8,1),1.8,7.6,angle=.44,shape='ELLIPSE')
light("Front",(-17,34,135),160,(1,.75,.89),10,10,shape='DISK')

light("Ruby kick",(95,119,-18),420,(1,.102,.07),5,3,shape='ELLIPSE')
light("Soft fill",(25,50,-81),1375,(1,.37,.43),6,5,shape='DISK')
light("Pinhole",(-48,-16,95),130,(1,.84,.87),1,1,shape="DISK")
def render(name):
    scene.render.filepath=str(out/(name+'.png'))
    bpy.ops.render.render(write_still=True)
if mode=='layers':
    # Crops use the very same percentage coordinates as the Android drawing stage.
    crops={'main':(2,28,72,97),'small':(52,32,99,80),'stem':(31,3,82,47),
           'leaf':(12,1,60,24),'bloom':(48,2,77,27)}
    assert resolution%100==0
    scene.render.use_border=True
    scene.render.use_crop_to_border=True
    scene.render.image_settings.file_format='WEBP'
    scene.render.image_settings.color_mode='RGBA'
    scene.render.image_settings.quality=96
    for name,(l,t,r,b) in crops.items():
        for obj,group in parts.items():
            # Keep natural occlusion at the stem sockets, even on a transparent layer.
            obj.is_holdout=name=='stem' and group in ('main','small')
            obj.visible_camera=group==name or obj.is_holdout
        scene.render.border_min_x=(l+.001)/100
        scene.render.border_max_x=(r+.001)/100
        scene.render.border_min_y=(100-b+.001)/100
        scene.render.border_max_y=(100-t+.001)/100
        scene.render.filepath=str(out/('living_cherry_'+name+'.webp'))
        bpy.ops.render.render(write_still=True)
else:
    render('proof')
