import json, os, re, subprocess, time, sqlite3, glob
import xml.etree.ElementTree as ET
OLD, NEW = "com.example.glucocalculateur", "fr.enneite.glucocalculateur"
os.makedirs("out", exist_ok=True)
def adb(*a, check=True):
    r = subprocess.run(["adb", *a], capture_output=True, text=True)
    if check and r.returncode: raise SystemExit(f"adb {a}: {r.stdout}{r.stderr}")
    return r.stdout
n = 0
def shot(tag):
    global n; n += 1
    with open(f"out/{n:02d}-{tag}.png", "wb") as f: f.write(subprocess.run(["adb","exec-out","screencap","-p"],capture_output=True).stdout)
def nodes():
    adb("shell","uiautomator","dump","/sdcard/u.xml",check=False)
    try: return list(ET.fromstring(adb("exec-out","cat","/sdcard/u.xml")).iter("node"))
    except ET.ParseError: return []
def find(rx, last=False):
    m=[x for x in nodes() if re.fullmatch(rx, x.get("text") or "", re.I) or re.fullmatch(rx, x.get("content-desc") or "", re.I)]
    return m[-1 if last else 0] if m else None
def tap(rx, last=False, t=30):
    end=time.time()+t
    while time.time()<end:
        x=find(rx,last)
        if x is not None:
            a,b,c,d=map(int,re.findall(r"\d+",x.get("bounds")))
            adb("shell","input","tap",str((a+c)//2),str((b+d)//2)); print("tap",rx); time.sleep(2); return
        time.sleep(1)
    shot("introuvable"); print([ (x.get("text"),x.get("content-desc")) for x in nodes() if x.get("text") or x.get("content-desc")])
    print(adb("logcat","-d","-b","crash")[-4000:]); raise SystemExit(f"introuvable: {rx}")
def launch(p):
    adb("shell","monkey","-p",p,"-c","android.intent.category.LAUNCHER","1"); time.sleep(6)
def stop(p): adb("shell","am","force-stop",p); time.sleep(1)
def pull(p, tag):
    for s in ("","-wal","-shm"): adb("pull",f"/data/data/{p}/databases/gluco_database{s}",f"out/{tag}.db{s}",check=False)
    return sqlite3.connect(f"out/{tag}.db")
def sql(p, q): 
    open("/tmp/q.sql","w").write(q); adb("push","/tmp/q.sql","/data/local/tmp/q.sql")
    r=subprocess.run(["adb","shell",f"sqlite3 /data/data/{p}/databases/gluco_database < /data/local/tmp/q.sql && echo OK"],capture_output=True,text=True); print(r.stdout,r.stderr); assert "OK" in r.stdout
def meals(db):
    """Repas indépendants des identifiants : (nom, date, [(libellé, poids, glucides/100 g)])."""
    snap = "snapshotName" in [r[1] for r in db.execute("pragma table_info(meal_items)")]
    food={i:(nm.replace("\ufeff","").strip(),c) for i,nm,c in db.execute("select id,name,carbsPer100g from food")}
    rec={}
    for i,nm in db.execute("select id,name from recipes"):
        co=db.execute("select foodId,weightGrams from recipe_components where recipeId=?",(i,)).fetchall()
        w=sum(x[1] for x in co); rec[i]=(nm, sum(food[f][1]*g/100 for f,g in co)/w*100 if w else 0.0)
    out=[]
    for mid,nm,ts in db.execute("select id,name,dateTimestamp from meals"):
        its=[]
        for r in db.execute(f"select foodId,recipeId,weightGrams{',snapshotName,snapshotCarbsPer100g' if snap else ''} from meal_items where mealId=?",(mid,)):
            l,c = food[r[0]] if r[0] else rec[r[1]] if r[1] else r[3:5]
            its.append((l.lower(),r[2],round(c,6)))
        out.append((nm,ts,sorted(its)))
    return sorted(out)
adb("root"); time.sleep(3); adb("wait-for-device")
adb("install","apks/old.apk"); launch(OLD); shot("ancienne"); stop(OLD)
db=pull(OLD,"seed"); nf=db.execute("select count(*) from food").fetchone()[0]; print("version base",db.execute("pragma user_version").fetchone(),"aliments",nf)
assert db.execute("pragma user_version").fetchone()[0]==2 and nf>10
f=[r[0] for r in db.execute("select id from food order by id limit 6")]
q=["PRAGMA foreign_keys=ON;","INSERT INTO food(id,name,carbsPer100g) SELECT 9001,' '||upper(name),carbsPer100g FROM food WHERE id=%d;"%f[0],
   "INSERT INTO recipes(id,name) VALUES(1,'Gratin maison'),(2,'Recette vide');",
   f"INSERT INTO recipe_components(recipeId,foodId,weightGrams) VALUES(1,{f[1]},200),(1,9001,50.5);"]
for i in range(1,121):
    q.append(f"INSERT INTO meals(id,name,dateTimestamp) VALUES({i},'{['Petit-déjeuner','Déjeuner','Dîner'][i%3]}',{1788000000123+i*28800000});")
    q.append(f"INSERT INTO meal_items(mealId,foodId,recipeId,weightGrams) VALUES({i},{f[i%6]},NULL,{50+i}.5),({i},NULL,1,{100+i}),({i},9001,NULL,30);")
q.append("INSERT INTO meal_items(mealId,recipeId,weightGrams) VALUES(5,2,80);")
sql(OLD,"\n".join(q)); before=meals(pull(OLD,"avant")); assert len(before)==120
print(adb("install","-r","apks/transition.apk"))
launch(OLD); shot("transition"); tap("Settings|Paramètres"); 
for _ in range(3): adb("shell","input","swipe","500","1900","500","500","300"); time.sleep(1)
shot("parametres"); tap("Export|Exporter",last=True); shot("selecteur"); tap("Save|Enregistrer"); time.sleep(3); shot("exporte")
stop(OLD); migrated=meals(pull(OLD,"migre")); print("après migration, identiques :",migrated==before); assert migrated==before
path=adb("shell","find /sdcard/Download /sdcard/Documents -name 'gluco-backup*' 2>/dev/null",check=False).split()[0]
adb("pull",path,"out/backup.json"); b=json.load(open("out/backup.json")); print({k:len(v) for k,v in b.items() if isinstance(v,list)}); assert len(b["meals"])==120
adb("install","apks/new.apk"); launch(NEW)
def do_import(tag):
    tap("Settings|Paramètres")
    for _ in range(3): adb("shell","input","swipe","500","1900","500","500","300"); time.sleep(1)
    tap("Import|Importer",last=True); shot("choisir")
    tap(r"gluco-backup.*"); time.sleep(4); shot(tag)
do_import("importe"); stop(NEW); after=meals(pull(NEW,"nouvelle")); print("nouvelle app, repas :",len(after),"identiques :",after==before)
if after!=before:
    d=[(x,y) for x,y in zip(before,after) if x!=y]; print(len(d),d[:3])
assert after==before
launch(NEW); do_import("reimporte"); stop(NEW); again=meals(pull(NEW,"reimport")); print("réimport sans doublon :",again==before); assert again==before
print("packages",adb("shell","pm","list","packages","glucocalculateur").split()); print("SUCCES")
