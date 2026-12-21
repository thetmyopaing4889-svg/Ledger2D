import {readFileSync as read, writeFileSync as write} from 'node:fs'
import {resolve} from 'node:path'
const folder = resolve(process.argv[2])
const assets = {}
for (const name of ['main','small','stem','leaf','bloom']) {
  assets[name] = 'data:image/webp;base64,'+read(folder+'/'+name+'.webp').toString('base64')
}
write(folder+'/LivingCherry.html',read('stage.html','utf8').replace('/*layers*/{}', JSON.stringify(assets)))
