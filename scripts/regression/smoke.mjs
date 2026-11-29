import { chromium } from 'playwright-core'
import fs from 'node:fs'
import os from 'node:os'
const BASE=process.env.ANSU_API||'http://127.0.0.1:8080', WEB=process.env.ANSU_WEB||'http://127.0.0.1:4173'
const EDGE=process.env.EDGE_PATH||'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe'
const OUT=process.env.REGRESSION_OUT||os.tmpdir()+'/ansu-regression'
fs.mkdirSync(OUT,{recursive:true})
const alert=Number(process.env.ALERT_ID||112)
const login=async(b)=>(await (await fetch(BASE+'/api/auth/demo',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(b)})).json()).data
const roles={
  student:{body:{role:'student',dormId:314}, routes:['/m/home','/m/repairs','/m/qa','/m/notifications',`/m/alerts/${alert}`,`/m/learning/${alert}`], vp:[390,844]},
  manager:{body:{role:'manager'}, routes:['/admin/dashboard','/admin/appeals','/admin/repairs','/admin/briefings','/admin/analytics','/admin/regulations','/admin/quizzes','/admin/provenance','/admin/notifications'], vp:[1440,900]},
  admin:{body:{role:'admin'}, routes:['/admin/dashboard','/admin/provenance'], vp:[1440,900]},
  repair:{body:{role:'repair'}, routes:['/repair/workbench'], vp:[390,844]},
  counselor:{body:{role:'counselor'}, routes:['/counselor/overview'], vp:[1440,900]},
  guest:{body:{role:'guest'}, routes:['/admin/dashboard'], vp:[1440,900]},
  anon:{body:null, routes:['/login','/foo-bar-404'], vp:[390,844]},
}
const issues=[]; const results=[]
const b=await chromium.launch({executablePath:EDGE,headless:true})
for (const [role,def] of Object.entries(roles)) {
  const u=def.body?await login(def.body):null
  const c=await b.newContext({viewport:{width:def.vp[0],height:def.vp[1]}})
  if(u) await c.addInitScript(({t,user})=>{localStorage.setItem('ansu_token',t);localStorage.setItem('ansu_user',JSON.stringify(user))},{t:u.token,user:u.user})
  for (const path of def.routes) {
    const p=await c.newPage()
    const pageErrors=[], consoleErrors=[], badResponses=[]
    p.on('pageerror',e=>pageErrors.push(String(e).slice(0,140)))
    p.on('console',m=>{ if(m.type()==='error' && !m.text().includes('favicon')) consoleErrors.push(m.text().slice(0,140)) })
    p.on('response',r=>{ if(r.status()>=500) badResponses.push(`${r.status()} ${r.url().replace(BASE,'')}`) })
    let navError=''
    try { await p.goto(WEB+path,{waitUntil:'networkidle',timeout:20000}) } catch(e){ navError=String(e).slice(0,100) }
    await p.waitForTimeout(700)
    const m=await p.evaluate(()=>{
      const imgs=[...document.images].filter(i=>i.complete&&i.naturalWidth===0).map(i=>i.getAttribute('src')).slice(0,3)
      const h=document.querySelector('h1,h2')?.textContent?.trim().slice(0,40)||''
      return {ox:document.documentElement.scrollWidth>innerWidth+2, sw:document.documentElement.scrollWidth, txt:document.body.innerText.trim().length, h, imgs}
    })
    const item={role,path,...m,pageErrors,consoleErrors,badResponses,navError}
    results.push(item)
    const bad=m.ox||m.txt<40||m.imgs.length||pageErrors.length||consoleErrors.length||badResponses.length||navError
    if(bad){ issues.push(item); await p.screenshot({path:`${OUT}/${role}${path.replace(/[\/:]/g,'_')}.png`,fullPage:true}) }
    await p.close()
  }
  await c.close()
}
await b.close()
console.log(JSON.stringify({total:results.length,issues:issues.length,list:issues},null,1))
fs.writeFileSync(OUT+'/results.json',JSON.stringify(results,null,1))
