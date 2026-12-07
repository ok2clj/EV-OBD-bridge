#!/usr/bin/env python3
"""Structural inventory, not vehicle validation. Source data: CanZE GPL-3.0+ / OBDb CC BY-SA 4.0."""
import csv,json,re,argparse,collections,zipfile
from pathlib import Path
parser=argparse.ArgumentParser();parser.add_argument('--research',default='work/research');parser.add_argument('--current',default='work/research-current');parser.add_argument('--output',default='outputs');args=parser.parse_args()
out=Path(args.output);out.mkdir(parents=True,exist_ok=True)
profiles={p['id']:p for p in (json.loads(f.read_text()) for f in Path('app/src/main/assets/profiles').glob('*.json'))}
rows=[]
def classify(request,name,aligned,implemented):
 if implemented:return 'implemented'
 if not request:return 'passive_or_no_request'
 if not re.fullmatch('22[0-9A-Fa-f]{4}',request):return 'outside_supported_read_service'
 if 'supported in range' in name.lower():return 'capability_bitmap'
 if re.search(r'\bvin\b|identification|serial|configuration|gps|latitude|longitude',name,re.I):return 'identity_configuration_or_location_excluded'
 if not aligned:return 'special_decode_or_long_payload_required'
 return 'byte_aligned_candidate_requires_review'
for directory,pid in [('ZOE','zoe_ze40'),('ZOE_Ph2','zoe_ze50')]:
 root=Path(args.research)/'CanZE/app/src/main/assets'/directory
 for f in sorted(root.glob('*Fields*.csv')):
  for line,r in enumerate(csv.reader(f.open()),1):
   if len(r)<12 or r[0].startswith('#'):continue
   req=r[8].upper();name=r[11]
   try:
    start,end=int(r[2]),int(r[3]);bits=end-start+1
    numeric=float(r[4]);offset=float(r[5]);aligned=start>=24 and start%8==0 and bits in [8,16,24,32] and end<56
   except ValueError:aligned=False;start=end=-1
   implemented=any(m['request']==req and m['responseHeader'].upper()==r[1].upper() and start==24+m['offset']*8 and end==start+m['bytes']*8-1 for m in profiles[pid]['metrics'])
   rows.append(dict(source='CanZE/'+directory,file=f.name,line=line,request=req,name=name,classification=classify(req,name,aligned,implemented)))
for file,pid in [('ID4','vw_id4'),('Enyaq','skoda_enyaq_gen1')]:
 d=json.loads((Path(args.current)/(file+'.json')).read_text())
 for index,c in enumerate(d['commands']):
  req='22'+c['cmd']['22'].upper() if set(c['cmd'])=={'22'} else json.dumps(c['cmd'])
  for s in c.get('signals',[]):
   fmt=s.get('fmt',{});bix=fmt.get('bix',0);bits=fmt.get('len',0)
   aligned=bix%8==0 and bits in [8,16,24,32] and bix+bits<=32 and not any(k in fmt for k in ['map','rpn','enc','lookup'])
   rx=(c.get('pri','')+c.get('rax','')).upper()
   implemented=any(m['request']==req and m['responseHeader']==rx and m['offset']*8==bix and m['bytes']*8==bits for m in profiles[pid]['metrics'])
   rows.append(dict(source='OBDb/'+file,file='signalsets/v3/default.json',line=index+1,request=req,name=s.get('name',s['id']),classification=classify(req,s.get('name',s['id']),aligned,implemented)))
path=out/'parameter-audit-0.3.csv'
with path.open('w') as f:
 w=csv.DictWriter(f,fieldnames=['source','file','line','request','name','classification']);w.writeheader();w.writerows(rows)
summary={'date':'2026-12-07','scope':'All Fields CSV records in CanZE ZOE/ZOE_Ph2 and all signals in current OBDb ID4/Enyaq default signalsets. Structural screening only; not all candidates are individually validated or implemented. Unknown manufacturer-only parameters are outside this scope.','records':len(rows),'classifications':dict(collections.Counter(r['classification'] for r in rows)),'sources':{src:dict(collections.Counter(r['classification'] for r in rows if r['source']==src)) for src in sorted(set(r['source'] for r in rows))},'profile_metric_counts':{k:len(v['metrics']) for k,v in profiles.items()},'revisions':{k:v['sources'] for k,v in profiles.items()}}
Path('docs/parameter-audit-0.3-summary.json').write_text(json.dumps(summary,ensure_ascii=False,indent=2)+'\n')
with zipfile.ZipFile(out/'parameter-audit-0.3.zip','w',zipfile.ZIP_DEFLATED) as z:z.write(path,path.name);z.write('docs/parameter-audit-0.3-summary.json','summary.json');z.write('THIRD_PARTY.md');z.write('LICENSE');z.write('licenses/OBDb-CC-BY-SA-4.0.txt')
print(json.dumps({k:summary[k] for k in ['records','classifications','profile_metric_counts']},ensure_ascii=False))
