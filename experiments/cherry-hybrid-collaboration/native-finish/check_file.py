"""JS logic test for the standalone V9 metadata inspector. All input bytes are synthetic."""
from pathlib import Path
from tempfile import TemporaryDirectory
import hashlib
import struct
import subprocess
import zlib



def fixture(data, kind, tokenizer):
    raw = bytearray(256)
    def add(pos, fmt, *values):
        struct.pack_into('<'+fmt,raw,pos,*values)
    add(0,'8sIII4xQ',b'LITERTLM',1,2,3,256)
    add(32,'I',16)
    add(40,'4H',8,8,0,4)
    add(48,'ii',8,16)
    add(60,'3H',6,8,4)
    add(68,'ii',8,8)
    add(80,'III',2,28,72)
    for obj,k,a,b in [(112,5,256,256+len(data)),(160,kind,512,512+len(tokenizer))]:
        add(obj-12,'6H',12,24,0,8,16,4)
        add(obj,'iB3xQQ',12,k,a,b)
    return bytes(raw)+data+bytes(256-len(data))+tokenizer


if __name__=='__main__':
    with TemporaryDirectory() as tmp:
        root=Path(tmp)
        source=Path(__file__).with_name('Cherry-V9-Check.html').read_text()
        js = root/'check.mjs'
        js.write_text("""
import {readFileSync} from 'node:fs';
import assert from 'node:assert/strict';
const inputs={file:{files:[new Blob([readFileSync(process.argv[3])])]},out:{},status:{},copy:{}};
const document={getElementById:k=>inputs[k]};
const script=readFileSync(process.argv[2],'utf8').split('<script>')[1].split('</script>')[0];
new Function('document',script)(document);
await inputs.file.onchange();
assert.equal(inputs.file.disabled,false);
const text=inputs.status.textContent+' '+inputs.out.textContent;
assert.ok(text.includes(process.argv[4]),text);
""")
        def run(idx,raw,expect,edit=True,wrong=False):
            html=root/f'test{idx}.html'
            if edit:
                pin=hashlib.sha256(raw).hexdigest() if not wrong else '0'*64
                html.write_text(source.replace("const PIN='","const PIN='"+pin+"',unused='").replace('SIZE=293306368','SIZE='+str(len(raw))))
            else:
                html.write_text(source)
            data=root/'sample.bin'
            data.write_bytes(raw)
            subprocess.run(['node',js,html,data,expect],check=True)
        # Wire format: metadata -> TokenUnion -> packed TokenIds or literal.
        md=bytes.fromhex('12 06 0a 04 0a 02 01 02 12 03 12 01 61')
        sp=bytes.fromhex('0a 03 0a 01 78 0a 03 0a 01 61')
        raw=fixture(md,4,sp)
        run(1,raw,'မကိုက်ပါ',False)
        run(2,raw,'ids [1,2]\nstring "a" -> 1')
        run(3,raw,'မကိုက်ပါ',wrong=True)
        run(4,fixture(md,6,zlib.compress(b'{"added_tokens":[{"id":54,"content":"a"}]}')),'string "a" -> 54')
        run(5,fixture(md,4,b'bad'),'unresolved')
        run(6,fixture(md[:-1],4,sp),'မဖတ်နိုင်ပါ')
        run(7,raw[:24]+b'\xff'*8+raw[32:],'မဖတ်နိုင်ပါ')
        print('PASS offline file inspector logic, seven synthetic controls')
