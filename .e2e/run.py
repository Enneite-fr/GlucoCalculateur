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
adb("shell","setprop persist.sys.locale fr-FR; setprop persist.sys.timezone Europe/Paris; stop; sleep 2; start"); time.sleep(20)
while adb("shell","getprop","sys.boot_completed",check=False).strip()!="1": time.sleep(2)
time.sleep(25); adb("shell","input","keyevent","82"); adb("shell","input","keyevent","3")
adb("install","apks/old.apk"); launch(OLD); shot("ancienne"); stop(OLD)
db=pull(OLD,"seed"); nf=db.execute("select count(*) from food").fetchone()[0]; print("version base",db.execute("pragma user_version").fetchone(),"aliments",nf)
assert db.execute("pragma user_version").fetchone()[0]==2 and nf>10
f=[r[0] for r in db.execute("select id from food order by id limit 6")]
q=["PRAGMA foreign_keys=ON;","INSERT INTO food(id,name,carbsPer100g) SELECT 9001,' '||upper(name),carbsPer100g FROM food WHERE id=%d;"%f[0],
   "INSERT INTO recipes(id,name) VALUES(1,'Gratin maison'),(2,'Recette vide');",
   f"INSERT INTO recipe_components(recipeId,foodId,weightGrams) VALUES(1,{f[1]},200),(1,9001,50.5);"]
for i in range(1,37):
    q.append(f"INSERT INTO meals(id,name,dateTimestamp) VALUES({i},'{['Petit-déjeuner','Déjeuner','Dîner'][i%3]}',{1788000000123+i*28800000});")
    q.append(f"INSERT INTO meal_items(mealId,foodId,recipeId,weightGrams) VALUES({i},{f[i%6]},NULL,{50+i}.5),({i},NULL,1,{100+i}),({i},9001,NULL,30);")
q.append("INSERT INTO meal_items(mealId,recipeId,weightGrams) VALUES(5,2,80);")
q.append(f"INSERT INTO meals VALUES(200,'Réveillon : dinde & bûche (24)',{1788000000123+90*28800000+5});")
q += [f"INSERT INTO meal_items(mealId,foodId,weightGrams) VALUES(200,{f[k%6]},{10+k}.25);" for k in range(14)]
q.append(f"INSERT INTO meals VALUES(201,'Goûter',{1788000000123+91*28800000});INSERT INTO meal_items(mealId,foodId,weightGrams) VALUES(201,{f[2]},33);")
sql(OLD,"\n".join(q)); before=meals(pull(OLD,"avant")); assert len(before)==38
def do_import(tag, fichier=r"gluco-backup.*"):
    tap("Settings|Paramètres")
    for _ in range(3): adb("shell","input","swipe","500","1900","500","500","300"); time.sleep(1)
    tap("Import|Importer",last=True); shot("choisir")
    tap(fichier); time.sleep(4); shot(tag)
launch(OLD); adb("shell","uiautomator","dump","/sdcard/u.xml",check=False); adb("pull","/sdcard/u.xml","out/ancienne.xml",check=False)
t0=time.time(); r=subprocess.run(["pwsh","-File","outils/recuperer-repas.ps1","-Sortie","out/gluco-repas.json"],text=True,capture_output=True)
print(r.stdout,r.stderr,"durée",round(time.time()-t0)); shot("apres-script"); assert r.returncode==0
stop(OLD); assert meals(pull(OLD,"apres-script"))==before, "ancienne base modifiée"
adb("install","apks/new.apk"); launch(NEW); do_import("importe-script", r"gluco-repas.*"); stop(NEW)
lu=meals(pull(NEW,"nouvelle-script")); print("repas lus:",len(lu),"attendus:",len(before))
norm=lambda m:sorted((n,t//60000,sorted((l,round(w,2)) for l,w,c in its)) for n,t,its in m)
tot=lambda m:{(n,t//60000):sum(w*c/100 for l,w,c in its) for n,t,its in m}
assert norm(lu)==norm(before); a,b_=tot(lu),tot(before); ecart=max(abs(a[x]-b_[x]) for x in a); print("écart max glucides:",ecart); assert ecart<0.1
print("SCRIPT OK"); adb("uninstall",NEW)
print(adb("install","-r","apks/transition.apk"))
launch(OLD); shot("transition"); tap("Settings|Paramètres"); 
for _ in range(3): adb("shell","input","swipe","500","1900","500","500","300"); time.sleep(1)
shot("parametres"); tap("Export|Exporter",last=True); shot("selecteur"); tap("Save|Enregistrer"); time.sleep(3); shot("exporte")
stop(OLD); migrated=meals(pull(OLD,"migre")); print("après migration, identiques :",migrated==before); assert migrated==before
path=adb("shell","find /sdcard/Download /sdcard/Documents -name 'gluco-backup*' 2>/dev/null",check=False).split()[0]
adb("pull",path,"out/backup.json"); b=json.load(open("out/backup.json")); print({k:len(v) for k,v in b.items() if isinstance(v,list)}); assert len(b["meals"])==38
adb("install","apks/new.apk"); launch(NEW)
do_import("importe"); stop(NEW); after=meals(pull(NEW,"nouvelle")); print("nouvelle app, repas :",len(after),"identiques :",after==before)
if after!=before:
    d=[(x,y) for x,y in zip(before,after) if x!=y]; print(len(d),d[:3])
assert after==before
launch(NEW); do_import("reimporte"); stop(NEW); again=meals(pull(NEW,"reimport")); print("réimport sans doublon :",again==before); assert again==before
print("packages",adb("shell","pm","list","packages","glucocalculateur").split()); print("SUCCES")
