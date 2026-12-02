(() => {
 'use strict';
 const {t,code}=window.PccI18n,NS='http://www.w3.org/2000/svg';
 const map=document.getElementById('railMap'),panel=document.createElement('section');panel.id='maneuverPanel';panel.className='maneuver-panel';panel.hidden=true;document.getElementById('inspector').before(panel);
 const layer=document.createElementNS(NS,'g');layer.id='maneuverIntentLayer';layer.setAttribute('pointer-events','none');map.insertBefore(layer,document.getElementById('trainLayer'));
 let report=null,offset=0,selected=null,enabled=false,revision=null,generation=0,key='';
 const element=(tag,text)=>{const e=document.createElement(tag);e.textContent=text;return e;};
 const svg=(tag,attrs)=>{const e=document.createElementNS(NS,tag);for(const [k,v]of Object.entries(attrs))e.setAttribute(k,String(v));return e;};
 const coordinate=p=>`${p.world} ${Number(p.x).toFixed(1)}, ${Number(p.y).toFixed(1)}, ${Number(p.z).toFixed(1)}`;
 const valid=p=>p&&typeof p.world==='string'&&[p.x,p.y,p.z].every(Number.isFinite);
 function render(){
  const train=report?.trains?.find(v=>v.id===selected),intent=train?.intention,now=Date.now()+offset;
  const current=enabled&&report?.status==='AVAILABLE'&&train?.fresh&&intent?.planningOnly===true&&String(report.graphRevision)===String(revision)&&String(intent.graphRevision)===String(revision)
   &&now>=report.emittedAtMillis&&now-report.emittedAtMillis<=3500&&now>=intent.observedAtMillis&&now-intent.observedAtMillis<=1500;
  const rect=map.getBoundingClientRect(),view=map.viewBox.baseVal,u=Math.max(view.width/Math.max(1,rect.width),view.height/Math.max(1,rect.height),.01);
  const next=JSON.stringify([selected,current,generation,PccI18n.language,u,document.getElementById('layerLive').checked]);if(next===key)return;key=next;
  layer.replaceChildren();panel.replaceChildren();panel.hidden=!selected;if(!selected)return;
  panel.append(element('h3',t('Automatic driving intent')),element('p',t('Plan only; movement requires valid MA')));
  if(!current){
   panel.append(element('p',t('Intent unavailable or stale')));
   const why=report?.status!=='AVAILABLE'?'Operating data unavailable':!train?'No intent reported for this train':!intent?'No usable plan geometry':!train.fresh||now-intent.observedAtMillis>1500?'Train observation stale':String(report.graphRevision)!==String(revision)||String(intent.graphRevision)!==String(revision)?'Intent graph version differs':'Tracking or snapshot time unavailable';
   panel.append(element('p',t(why)));
   if(train?.phase||train?.reason)panel.append(element('p',t('Last reported task: {phase}; {reason}',{phase:code(train.phase),reason:train.reason||'--'})));
   return;
  }
  panel.append(element('p',t('Leg {current}/{total}; {count} reversals remaining',{current:intent.currentLeg,total:intent.totalLegs,count:intent.remainingReversals})),element('p',`${code(intent.phase)} · ${intent.reason||''}`),element('p',t('Whole-tail point clearance: {distance} blocks',{distance:Number(intent.clearanceBlocks).toFixed(1)})));
  const list=document.createElement('ol');panel.append(list);
  for(const leg of (intent.legs||[]).slice(0,5)){
   const row=document.createElement('li');row.append(element('strong',t('Leg {number}',{number:leg.number})));
   if(leg.reverseBefore&&valid(leg.reversalAt))row.append(element('p',t('Reverse at {position}',{position:coordinate(leg.reversalAt)})));
   if(valid(leg.stop))row.append(element('p',t('Stop at {position}',{position:coordinate(leg.stop)})));list.append(row);
   if(!document.getElementById('layerLive').checked)continue;
   for(const segment of (leg.segments||[]).slice(0,256)){
    const points=(segment.points||[]).slice(0,512).filter(p=>valid(p)&&p.world===train.position?.world);
    if(points.length<2)continue;
    layer.append(svg('polyline',{points:points.map(p=>`${p.x-.5},${p.z-.5}`).join(' '),class:'maneuver-intent-path'}));
    const step=Math.max(1,Math.floor(points.length/8));for(let i=step;i<points.length;i+=step){const a=points[i-1],b=points[i],dx=b.x-a.x,dz=b.z-a.z,n=Math.hypot(dx,dz);if(n<.001)continue;const x=dx/n,z=dz/n,X=b.x-.5,Z=b.z-.5;
     layer.append(svg('path',{d:`M ${X-6*u*x+3*u*z},${Z-6*u*z-3*u*x} L ${X},${Z} L ${X-6*u*x-3*u*z},${Z-6*u*z+3*u*x}`,class:'maneuver-intent-arrow'}));}
   }
   if(leg.reverseBefore&&valid(leg.reversalAt)){const p=leg.reversalAt,marker=svg('g',{class:'maneuver-reversal-marker'});marker.append(svg('circle',{cx:p.x-.5,cy:p.z-.5,r:7*u}));const text=svg('text',{x:p.x-.5+9*u,y:p.z-.5-9*u,'font-size':12*u});text.textContent=`↶ ${leg.number}`;marker.append(text);layer.append(marker);}
  }
 }
 document.getElementById('languageSelect').addEventListener('change',render);document.getElementById('layerLive').addEventListener('change',render);
 window.PccIntentUI={update(value,serverNow){report=value;offset=Number(serverNow||Date.now())-Date.now();generation++;render();},select(id,available,graphRevision){selected=id;enabled=available;revision=graphRevision;render();}};
})();
