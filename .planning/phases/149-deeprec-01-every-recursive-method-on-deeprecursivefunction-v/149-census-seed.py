import re,subprocess,sys
files=subprocess.check_output(['git','ls-files','*.kt'],text=True).split()
files=[f for f in files if '/src/main/' in f and not f.startswith('examples/') and '/resources/' not in f]
fre=re.compile(r'^(\s*)((?:(?:private|internal|public|protected|override|inline|operator|infix|tailrec|suspend|open|abstract|final|actual|expect)\s+)*)fun\s+(?:<[^>]*>\s*)?(?:[\w.<>?, \[\]*]+?\.)?(\w+)\s*\(')
out=[]
for f in files:
    lines=open(f).read().split('\n')
    i=0
    while i<len(lines):
        m=fre.match(lines[i])
        if not m: i+=1; continue
        name=m.group(3); mods=m.group(2)
        # find body: from line i until indentation-based end: next line with indent <= m.group(1) that starts with '}' or a new decl after body start
        ind=len(m.group(1))
        j=i
        depth=0; started=False; end=i
        while j<len(lines):
            l=lines[j]
            for ch in l:
                if ch=='{': depth+=1; started=True
                elif ch=='}': depth-=1
            if started and depth<=0: end=j; break
            if not started and j>i and re.match(r'^\s{0,%d}\S'%ind,l) and not l.strip().startswith(('.','&&','||','?','+','-',')','=',':')) and not lines[j-1].rstrip().endswith(('=','(',',','->','&&','||','+')):
                end=j-1; break
            j+=1
        else: end=len(lines)-1
        body='\n'.join(lines[i+1:end+1])
        calls=len(re.findall(r'(?<![\w.])'+re.escape(name)+r'\s*\(|\.'+re.escape(name)+r'\s*\(',body))
        if calls>0 and name not in ('invoke','equals','hashCode','toString','get','map','of'):
            out.append((f,i+1,name,'tailrec' in mods,calls))
        i+=1
for f,l,n,t,c in out: print(f"{f}:{l}\t{n}\t{'tailrec' if t else ''}\t{c}")
print(len(out),file=sys.stderr)
