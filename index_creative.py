"""Generate item -> texture names from an extracted 1.21.11 client. No pixels are copied."""
from pathlib import Path
import json,sys,functools
assets=Path(sys.argv[1] if len(sys.argv)>1 else 'named/assets/minecraft')
textures={k.split('/textures/',1)[-1][:-4] for k in Path('meta/void-textures.txt').read_text().splitlines() if '/textures/' in k}
@functools.cache
def model(n):
 p=assets/'models'/(n.removeprefix('minecraft:')+'.json')
 if not p.exists():return {}
 d=json.loads(p.read_bytes())
 return {**(model(d['parent']) if 'parent' in d else {}),**d.get('textures',{})}
def flatten(d):
 if isinstance(d,list):
  for v in d: yield from flatten(v)
 elif isinstance(d,dict):
  if d.get("type")=="minecraft:model" and isinstance(d.get("model"),str):
   tex=model(d['model'])
   for k,v in sorted(tex.items(),key=lambda kv:kv[0]=='particle'):
    for _ in range(10):
     if not v.startswith('#'):break
     v=tex.get(v[1:],'')
    yield v.removeprefix('minecraft:')
  for k,v in sorted(d.items(),key=lambda kv:kv[0] not in ('fallback','on_false')):yield from flatten(v)
special={'chest':'chest/normal','trapped_chest':'chest/trapped','ender_chest':'chest/ender','conduit':'conduit/base','shield':'shield_base_nopattern','decorated_pot':'decorated_pot/decorated_pot_side','player_head':'player/wide/steve','skeleton_skull':'skeleton/skeleton','wither_skeleton_skull':'skeleton/wither_skeleton','zombie_head':'zombie/zombie','creeper_head':'creeper/creeper','piglin_head':'piglin/piglin','dragon_head':'enderdragon/dragon','trident':'trident'}
rows=[]
for p in sorted((assets/'items').glob('*.json')):
 n=p.stem
 keys=['item/'+n,'block/'+n]
 if n.endswith('copper_chest'):
  stage=n.removeprefix('waxed_').removesuffix('copper_chest').strip('_')
  keys.append('entity/chest/copper'+('_'+stage if stage else ''))
 if n.endswith('copper_golem_statue'):keys.append('entity/copper_golem/'+n.removeprefix('waxed_').removesuffix('_statue'))
 if n in special:keys.append('entity/'+special[n])
 if n.endswith('_bed'):keys.append('entity/bed/'+n[:-4])
 if n.endswith('_banner'):keys.append('entity/banner_base')
 if n.endswith('shulker_box'):keys.append('entity/shulker/shulker'+('_'+n[:-12] if n!='shulker_box' else ''))
 keys.extend(flatten(json.loads(p.read_bytes())))
 keys=list(dict.fromkeys(k for k in keys if k in textures and '/trim' not in k))
 keys.sort(key=lambda k: 0 if k.endswith('/'+n) or k.endswith('/'+n+'_side') else 1 if k.split('/')[-1].startswith(n+'_') else 2)
 if not keys:print(n,end=' ')
 else:rows.append(n+' '+' '.join(keys))
print(len(rows))
Path("meta/creative-items.txt").write_text('\n'.join(rows)+'\n')
