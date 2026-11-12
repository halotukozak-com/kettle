import csv,glob,re,collections,sys
rows=[]
for f in sorted(glob.glob('*.tsv')):
    rows+=list(csv.DictReader(open(f),delimiter='\t'))
def kinds(r):
    return dict((k,int(v)) for k,v in re.findall(r'(\w+)=(\d+)',r['ops']))
jars=collections.OrderedDict()
for r in rows: jars.setdefault(r['jar'],[]).append(r)
def stats(rs):
    fn=[r for r in rs if r['verdict']!='ANON-BODY']
    sim=[r for r in fn if r['verdict']=='SIMPLE']
    lam=[r for r in fn if r['verdict']=='NONSIMPLE:crossinline-lambda']
    ty=[r for r in fn if r['verdict'].startswith('NONSIMPLE:') and 'TYPE_OF' in r['verdict']]
    k=collections.Counter()
    for r in fn:
        for a,b in kinds(r).items(): k[a]+=b
    ka=collections.Counter()
    for r in rs:
        for a,b in kinds(r).items(): ka[a]+=b
    return fn,sim,lam,ty,k,ka
print('| jar | marker-bearing functions | SIMPLE | crossinline-lambda | TYPE_OF | simple % | IS | AS | SAFE_AS | JAVA_CLASS | NEW_ARRAY | ENUM | TYPE_OF | anon bodies |')
print('|---|---|---|---|---|---|---|---|---|---|---|---|---|---|')
T=[0]*5
tk=collections.Counter()
for j,rs in jars.items():
    fn,sim,lam,ty,k,ka=stats(rs)
    anon=len(rs)-len(fn)
    print(f"| {j} | {len(fn)} | {len(sim)} | {len(lam)} | {len(ty)} | {100*len(sim)/len(fn):.1f} | {k['IS']} | {k['AS']} | {k['SAFE_AS']} | {k['JAVA_CLASS']} | {k['NEW_ARRAY']} | {k['ENUM_REIFIED']} | {k['TYPE_OF']} | {anon} |")
    T[0]+=len(fn);T[1]+=len(sim);T[2]+=len(lam);T[3]+=len(ty);T[4]+=anon
    tk.update(k)
print(f"| TOTAL | {T[0]} | {T[1]} | {T[2]} | {T[3]} | {100*T[1]/T[0]:.1f} | {tk['IS']} | {tk['AS']} | {tk['SAFE_AS']} | {tk['JAVA_CLASS']} | {tk['NEW_ARRAY']} | {tk['ENUM_REIFIED']} | {tk['TYPE_OF']} | {T[4]} |")
print()
# target libs only
tg=['kotest-assertions-core','ktor-server-core','ktor-utils','ktor-http','arrow-core']
S=[0,0,0]
for j in tg:
    fn,sim,lam,ty,k,ka=stats(jars[j]); S[0]+=len(fn);S[1]+=len(sim);S[2]+=len(lam)
print('target libs (kotest, ktor x3, arrow-core): fn',S[0],'simple',S[1],'pct %.1f'%(100*S[1]/S[0]),'lambda',S[2])
# simple+lambda-with-only-simple-ops
alt=0;n=0
for j in tg:
    fn,*_=stats(jars[j])
    for r in fn:
        n+=1
        if all(a in('IS','AS','SAFE_AS','JAVA_CLASS') for a in kinds(r)): alt+=1
print('ignoring lambda flag, only-simple-ops: ',alt,n,'%.1f'%(100*alt/n))
print('unique (class,method) target simple:')
