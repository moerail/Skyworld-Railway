const fs=require('node:fs'),path=require('node:path'),http=require('node:http'),assert=require('node:assert/strict'),{spawn}=require('node:child_process');
const web=path.resolve(__dirname,'../src/main/resources/web'),out=path.resolve(__dirname,'../../Common/target');fs.mkdirSync(out,{recursive:true});
const profile=fs.mkdtempSync(path.join(out,'competition-browser-')),delay=ms=>new Promise(r=>setTimeout(r,ms));
let phase='STOPPING',stale=false;const writes=[];
const data=()=>({session:'test-session',sequence:1,observedAt:Date.now()-(stale?10000:0),status:'AVAILABLE',groups:[{id:'competition-one',generation:1,graphRevision:1,phase,reason:'等待整组连续停稳',stoppedMillis:3000,requiredStopMillis:5000,active:phase==='RUNNING'?'A':null,completed:phase==='COMPLETE'?2:0,total:2,members:[
  {train:'A',lease:'a',name:'Alpha <img src=x onerror=window.xss=1>',order:1,action:phase==='RUNNING'?'RUN':phase==='COMPLETE'?'CLEAR':phase==='STOPPING'?'STOP':'RELEASE'},
  {train:'B',lease:'b',name:'Beta',order:2,action:phase==='RUNNING'?'WAIT':phase==='COMPLETE'?'CLEAR':'STOP'},
  {train:'C',lease:'c',name:'Late',order:0,late:true,action:phase==='COMPLETE'?'CLEAR':'RELEASE'}]}]});
const rail=x=>({world:'world',x,y:64,z:0});
const server=http.createServer((req,res)=>{
  if(req.method!=='GET')writes.push(req.method+' '+req.url);
  const json=v=>{res.writeHead(200,{'Content-Type':'application/json'});res.end(JSON.stringify(v));};
  if(req.url==='/api/v5/config')return json({updateMode:'poll',pollIntervalMillis:250,controlEnabled:false});
  if(req.url==='/api/v5/graph')return json({revision:1,nodes:[{id:'a',type:'balise',name:'A',rail:rail(0)},{id:'b',type:'balise',name:'B',rail:rail(100)}],edges:[{id:'ab',from:'a',to:'b',distanceMeters:100,path:[{...rail(0),distanceMeters:0},{...rail(100),distanceMeters:100}]}]});
  if(req.url==='/api/v5/trains')return json({schemaVersion:5,serverTimeMillis:Date.now(),graphRevision:1,serviceStatus:'AVAILABLE',trains:[],trafficCompetition:data()});
  if(req.url.startsWith('/api/'))return json({status:'UNAVAILABLE',lines:[],devices:[],depots:[],routes:[],events:[]});
  const name=req.url==='/'?'index.html':req.url.replace('/assets/','');if(!/^[\w.-]+$/.test(name)){res.writeHead(404);return res.end();}
  try{res.writeHead(200,{'Content-Type':name.endsWith('.js')?'text/javascript':name.endsWith('.css')?'text/css':name.endsWith('.html')?'text/html':'image/png'});res.end(fs.readFileSync(path.join(web,name)));}catch{res.writeHead(404);res.end();}
});
async function connect(url){const socket=new WebSocket(url),pending=new Map(),errors=[];let sequence=0;
 await new Promise((resolve,reject)=>{socket.addEventListener('open',resolve,{once:true});socket.addEventListener('error',reject,{once:true});});
 socket.addEventListener('message',event=>{const m=JSON.parse(event.data);if(m.id){const waiter=pending.get(m.id);if(waiter){pending.delete(m.id);clearTimeout(waiter.timer);m.error?waiter.reject(Error(JSON.stringify(m.error))):waiter.resolve(m.result);}}if(m.method==='Runtime.exceptionThrown')errors.push(m.params.exceptionDetails.exception?.description||m.params.exceptionDetails.text);});
 function call(method,params={}){return new Promise((resolve,reject)=>{const id=++sequence,timer=setTimeout(()=>reject(Error('CDP timeout '+method)),15000);pending.set(id,{resolve,reject,timer});socket.send(JSON.stringify({id,method,params}));});}
 async function evaluate(expression){const r=await call('Runtime.evaluate',{expression,returnByValue:true,awaitPromise:true});if(r.exceptionDetails)throw Error(r.exceptionDetails.text);return r.result.value;}
 return {call,evaluate,errors,close:()=>socket.close()};}
(async()=>{let browser,cdp;await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
 try{
  const exe=process.env.PCC_BROWSER||'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe';
  browser=spawn(exe,['--headless=new','--disable-gpu','--no-first-run','--no-default-browser-check','--remote-debugging-port=0','--user-data-dir='+profile,'about:blank'],{windowsHide:true,stdio:'ignore'});
  const portFile=path.join(profile,'DevToolsActivePort');for(let i=0;i<150&&!fs.existsSync(portFile);i++)await delay(100);assert(fs.existsSync(portFile));
  const port=fs.readFileSync(portFile,'utf8').split('\n')[0];const targets=await(await fetch('http://127.0.0.1:'+port+'/json/list')).json();cdp=await connect(targets.find(t=>t.type==='page').webSocketDebuggerUrl);
  await cdp.call('Page.enable');await cdp.call('Runtime.enable');await cdp.call('Emulation.setDeviceMetricsOverride',{width:1440,height:1000,deviceScaleFactor:1,mobile:false});
  await cdp.call('Page.navigate',{url:'http://127.0.0.1:'+server.address().port});
  async function wait(expression){for(let i=0;i<70;i++){if(await cdp.evaluate(expression))return;await delay(100);}throw Error('Timeout '+expression);}
  await wait(`document.querySelectorAll('.competition-card').length===1`);
  for(const language of ['zh','en','fr','ja']){
    await cdp.evaluate(`document.getElementById('languageSelect').value='${language}';document.getElementById('languageSelect').dispatchEvent(new Event('change',{bubbles:true}));true`);
    await delay(350);const text=await cdp.evaluate(`document.getElementById('competitionPanel').textContent`);assert(text.includes('3/5'));assert(!text.includes('Competition action '));assert(!text.includes('Competition STOPPING'));
  }
  phase='RUNNING';await wait(`document.querySelector('.competition-active')?.textContent.includes('Alpha')`);
  assert.equal(await cdp.evaluate(`document.querySelectorAll('#competitionGroups img').length`),0);assert.equal(await cdp.evaluate('!!window.xss'),false);
  assert.equal(await cdp.evaluate(`document.querySelectorAll('#competitionGroups li').length`),3);
  await cdp.evaluate(`document.getElementById('languageSelect').value='zh';document.getElementById('languageSelect').dispatchEvent(new Event('change',{bubbles:true}));true`);await delay(300);
  assert((await cdp.evaluate(`document.getElementById('competitionPanel').textContent`)).includes('下一批等待'));
  const shot=await cdp.call('Page.captureScreenshot',{format:'png'});fs.writeFileSync(path.join(out,'pcc-competition.png'),Buffer.from(shot.data,'base64'));
  stale=true;await wait(`document.getElementById('competitionStatus').textContent.includes('不可用')`);
  assert(!(await cdp.evaluate(`document.getElementById('competitionGroups').textContent`)).includes('已获区域准入'));
  stale=false;phase='COMPLETE';await wait(`document.getElementById('competitionGroups').textContent.includes('2/2')`);
  assert.deepEqual(cdp.errors,[]);assert.deepEqual(writes,[]);console.log('PASS real PCC polling, competition progress/FIFO/late queue, four languages, stale hold, escaped train names, completion and no writes');
 }finally{if(cdp){await cdp.call('Browser.close').catch(()=>{});cdp.close();}if(browser&&browser.exitCode==null)browser.kill();server.close();}
})().catch(error=>{console.error(error.stack);process.exitCode=1;});
