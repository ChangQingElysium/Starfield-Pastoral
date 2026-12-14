'use strict';
const $ = id => document.getElementById(id);
const categories = ['家具陈设','建筑建材','机器设备','农田植物','节日场景','其他方块'];
const featured = ['chair_1','retro_bed','junimo_bookcase','jungle_fish_tank','upright_piano','retro_dresser','cat_tree','radio','bird_house','small_junimo_plush','joja_cola_tea_table','wizard_fireplace'];
const caches = {}, selected = new Map(), undoStack = [];
let mode='block', scope='library', cat='', action='add', page=0, result=[], active=null, view=0, drag=null;
let writes=Promise.resolve(), saving=0, saveError=false, filePath='', anchor=null;
const pageSize=48;
function el(tag,cls,label){const e=document.createElement(tag);if(cls)e.className=cls;if(label!==undefined)e.textContent=label;return e;}
async function api(url,opts){const res=await fetch(url,opts);if(!res.ok)throw new Error('读取或写入失败 ('+res.status+')');return res.json();}
const version=Date.now().toString(36);
const preview=(key,v=0,large=false)=>'/api/preview?'+new URLSearchParams({key,view:v,large:large?'1':'0',version});
const icon=key=>'/api/icon?'+new URLSearchParams({key,version});
function status(message,error=false){$('save').textContent=message;$('save').classList.toggle('error',error);$('save').title=filePath;}
async function load(mode){
  if(!caches[mode]){
    const rows=await api('/api/index?mode='+mode);
    const priority=id=>{const n=featured.indexOf(id);return n<0?999:n;};
    rows.sort((a,b)=>priority(a.id)-priority(b.id)||a.id.localeCompare(b.id,'en'));
    caches[mode]=rows;
  }
}
function source(){return scope==='queue'?[...selected.values()]:(caches[mode]||[]);}
function render(){
  const rows=source(),query=$('search').value.trim().toLowerCase().split(/\s+/).filter(Boolean);
  const hits=rows.filter(r=>query.every(q=>(r.name+' '+r.id+' '+r.path).toLowerCase().includes(q)));
  result=cat?hits.filter(r=>r.category===cat):hits;
  page=Math.max(0,Math.min(page,Math.ceil(result.length/pageSize)-1));
  $('total').textContent=(caches[mode]||[]).length.toLocaleString();$('count').textContent=selected.size;
  $('library').classList.toggle('active',scope==='library');$('queue').classList.toggle('active',scope==='queue');
  $('title').textContent=scope==='queue'?'待返工清单':'方块模型库';$('crumb').textContent=scope==='queue'?'待返工':'模型库';
  $('modes').hidden=scope==='queue';$('undo').disabled=!undoStack.length;
  $('cats').replaceChildren();
  for(const label of ['',...categories]){
    const b=el('button','cat'+(cat===label?' active':''));b.append(el('span','',label||'全部分类'),el('b','',label?hits.filter(r=>r.category===label).length:hits.length));
    b.onclick=()=>{cat=label;page=0;render();};$('cats').append(b);
  }
  document.querySelectorAll('[data-mode]').forEach(b=>b.classList.toggle('active',b.dataset.mode===mode));
  document.querySelectorAll('[data-action]').forEach(b=>b.classList.toggle('active',b.dataset.action===action));
  $('matches').textContent=result.length.toLocaleString()+' 项'+(cat?' · '+cat:'');
  $('grid').replaceChildren(...result.slice(page*pageSize,(page+1)*pageSize).map(card));
  $('empty').hidden=!!result.length;$('empty').textContent=scope==='queue'&&!selected.size?'清单还是空的。在模型库中点选或框选要返工的模型。':'没有匹配的模型';
  $('range').textContent=result.length?(page*pageSize+1)+' – '+Math.min(result.length,(page+1)*pageSize)+' / '+result.length:'';
  $('page').textContent=(page+1)+' / '+Math.max(1,Math.ceil(result.length/pageSize));
  $('prev').disabled=page===0;$('next').disabled=(page+1)*pageSize>=result.length;
}
function card(r){
  const marked=selected.has(r.key),c=el('article','card'+(marked?' selected':''));c.tabIndex=0;c.dataset.key=r.key;
  c.setAttribute('aria-label',r.name+(marked?'，已标记':'，未标记'));c.title=r.path;
  const surf=el('div','surface'),check=el('span','checkbox',marked?'✓':''),img=el('img'),zoom=el('button','zoom','⤢');
  zoom.title='放大预览';zoom.setAttribute('aria-label','放大 '+r.name);zoom.onclick=e=>{e.stopPropagation();openDetail(r);};
  img.draggable=false;img.loading='lazy';img.alt='';img.onerror=()=>{
    if(r.key.startsWith('block/')&&!img.dataset.icon){img.dataset.icon='1';img.src=icon(r.key);img.classList.add('icon-art');surf.append(el('span','icon-label','物品图'));return;}
    img.remove();surf.querySelector('.icon-label')?.remove();surf.append(el('span','fallback','无静态预览'));
  };img.src=preview(r.key);
  surf.append(img,check,zoom);const t=el('div','caption');t.append(el('strong','',r.name),el('code','',r.id));c.append(surf,t);
  c.onkeydown=e=>{if(e.target!==c)return;if(e.key===' '){e.preventDefault();toggle(r);}if(e.key==='Enter')openDetail(r);};
  c.onclick=e=>{if(e.detail===0&&e.target===c)toggle(r);};
  return c;
}
function toggle(r){change(selected.has(r.key)?[]:[r],selected.has(r.key)?[r]:[]);}
function change(add,remove,remember=true){
  add=add.filter(r=>!selected.has(r.key));remove=remove.filter(r=>selected.has(r.key));if(!add.length&&!remove.length)return;
  if(remember){undoStack.push({add:remove,remove:add});if(undoStack.length>60)undoStack.shift();}
  remove.forEach(r=>selected.delete(r.key));add.forEach(r=>selected.set(r.key,r));
  render();updateMark();persist(add.map(r=>r.key),remove.map(r=>r.key));
}
let failedOps=[];
function persist(add,remove){
  saving++;status('正在保存…');
  writes=writes.then(async()=>{
    failedOps.push({add,remove});
    try{
      while(failedOps.length){
        await api('/api/selection',{method:'POST',headers:{'Content-Type':'application/json','X-Review-Panel':'1'},body:JSON.stringify(failedOps[0])});failedOps.shift();
      }
      saveError=false;
    }catch{saveError=true;}
    saving--;if(!saving)status(saveError?'保存失败 · 点击重试':'✓ 已保存到本地',saveError);
  });
}
$('save').onclick=()=>{if(saveError&&!saving)persist([],[]);};
window.addEventListener('beforeunload',e=>{if(saving||saveError){e.preventDefault();e.returnValue='';}});
function undo(){const op=undoStack.pop();if(op)change(op.add,op.remove,false);}
$('undo').onclick=undo;
function nav(value){scope=value;cat='';page=0;anchor=null;$('search').value='';render();window.scrollTo(0,0);}
$('library').onclick=()=>nav('library');$('queue').onclick=()=>nav('queue');
document.querySelectorAll('[data-mode]').forEach(b=>b.onclick=async()=>{mode=b.dataset.mode;cat='';page=0;await load(mode);render();window.scrollTo(0,0);});
document.querySelectorAll('[data-action]').forEach(b=>b.onclick=()=>{action=b.dataset.action;render();});
$('search').oninput=()=>{page=0;anchor=null;render();};
for(const [id,delta] of [['prev',-1],['next',1]])$(id).onclick=()=>{page+=delta;render();window.scrollTo(0,0);};
function coords(e){return {x:e.clientX+scrollX,y:e.clientY+scrollY};}
function paintBox(){
  if(!drag||!drag.box)return;
  const a=drag.start,b={x:drag.x+scrollX,y:drag.y+scrollY};
  const left=Math.min(a.x,b.x)-scrollX,top=Math.min(a.y,b.y)-scrollY,right=Math.max(a.x,b.x)-scrollX,bottom=Math.max(a.y,b.y)-scrollY;
  Object.assign($('marquee').style,{left:left+'px',top:top+'px',width:right-left+'px',height:bottom-top+'px'});$('marquee').hidden=false;
  drag.keys=[];
  for(const c of $('grid').children){const r=c.getBoundingClientRect(),inside=r.left<right&&left<r.right&&r.top<bottom&&top<r.bottom;
    c.classList.toggle('pending-'+drag.op,inside);if(inside)drag.keys.push(c.dataset.key);}
}
function autoScroll(){if(!drag||!drag.box)return;
  const amount=drag.y>innerHeight-34?14:drag.y<70?-14:0;if(amount){window.scrollBy(0,amount);paintBox();}drag.raf=requestAnimationFrame(autoScroll);}
$('grid').onpointerdown=e=>{
  if(e.button!==0||e.target.closest('button')||drag)return;
  drag={id:e.pointerId,start:coords(e),x:e.clientX,y:e.clientY,key:e.target.closest('.card')?.dataset.key,op:e.altKey?'remove':action,shift:e.shiftKey,box:false,keys:[]};
  // Native touch scroll remains available; touch users can tap cards.
  $('grid').setPointerCapture(e.pointerId);
};
$('grid').onpointermove=e=>{
  if(!drag||e.pointerId!==drag.id)return;drag.x=e.clientX;drag.y=e.clientY;
  if(!drag.box&&e.pointerType!=='touch'&&Math.hypot(e.pageX-drag.start.x,e.pageY-drag.start.y)>5){drag.box=true;autoScroll();}paintBox();
};
function finish(e,cancel){
  if(!drag||e.pointerId!==drag.id)return;
  const d=drag;drag=null;cancelAnimationFrame(d.raf);$('marquee').hidden=true;
  for(const c of $('grid').children)c.classList.remove('pending-add','pending-remove');
  if(cancel)return;
  const r=result.find(r=>r.key===d.key);
  if(d.box){const keys=new Set(d.keys),rows=result.filter(r=>keys.has(r.key));change(d.op==='add'?rows:[],d.op==='remove'?rows:[]);}
  else if(r){
    if(d.shift&&anchor&&result.some(x=>x.key===anchor)){const a=result.findIndex(x=>x.key===anchor),b=result.indexOf(r),range=result.slice(Math.min(a,b),Math.max(a,b)+1);change(d.op==='add'?range:[],d.op==='remove'?range:[]);}
    else if(d.op==='remove')change([],[r]);else toggle(r);
    anchor=r.key;
  }
}
$('grid').onpointerup=e=>finish(e,false);$('grid').onpointercancel=e=>finish(e,true);
let detailSeq=0;
async function openDetail(r){
  active=r;view=0;const n=++detailSeq;$('detailtitle').textContent=r.name;$('detailcat').textContent=r.category;$('detailpath').textContent=r.path;$('parts').replaceChildren();
  if(!$('detail').open)$('detail').showModal();updateLarge();updateMark();
  const info=await api('/api/detail?'+new URLSearchParams({key:r.key}));if(n!==detailSeq)return;
  if(info.blockstate_models?.length){
    const details=el('details');details.append(el('summary','','状态引用的模型文件（'+info.blockstate_models.length+'）'));
    details.ontoggle=async()=>{if(!details.open||details.children.length>1)return;await load('model');
      const map=new Map(caches.model.map(m=>[m.key,m]));
      for(const ref of info.blockstate_models){const model=map.get('model/'+ref.replace(/^stardewcraft:/,''));const b=el(model?'button':'div','part',ref);if(model)b.onclick=()=>openDetail(model);details.append(b);}
    };$('parts').append(details);
  }
}
function updateLarge(){$('large').dataset.icon='';$('large').classList.remove('icon-art');$('turn').disabled=false;$('large').hidden=false;$('noframe').hidden=true;$('large').src=preview(active.key,view,true);}
$('large').onerror=()=>{
  if(active?.key.startsWith('block/')&&!$('large').dataset.icon){
    $('large').dataset.icon='1';$('large').classList.add('icon-art');$('large').src=icon(active.key);
    $('detailcat').textContent=active.category+' · 物品图';$('turn').disabled=true;return;
  }
  $('large').hidden=true;$('noframe').hidden=false;$('turn').disabled=true;$('detailcat').textContent=active.category;
};
function updateMark(){if(active)$('mark').textContent=selected.has(active.key)?'✓ 已标记 · 取消':'＋ 加入返工清单';}
$('mark').onclick=()=>toggle(active);$('turn').onclick=()=>{view=(view+1)%4;updateLarge();};$('close').onclick=()=>$('detail').close();
$('export').onclick=async()=>{
  await writes;if(saveError){status('请先点击重试保存',true);return;}
  const records=await api('/api/selection');const a=el('a');a.href=URL.createObjectURL(new Blob([JSON.stringify({version:1,selected:records},null,2)],{type:'application/json'}));a.download='方块模型返工清单.json';a.click();setTimeout(()=>URL.revokeObjectURL(a.href),1000);
};
document.addEventListener('keydown',e=>{if($('detail').open||e.target.tagName==='INPUT')return;
  if(e.key==='/'){e.preventDefault();$('search').focus();}if((e.metaKey||e.ctrlKey)&&e.key.toLowerCase()==='z'){e.preventDefault();undo();}});
async function boot(){const [info,records]=await Promise.all([api('/api/info'),api('/api/selection'),load('block')]);filePath=info.file;records.forEach(r=>selected.set(r.key,r));render();status('✓ 已载入本地清单');}
boot().catch(e=>{status('加载失败 · 请刷新',true);$('matches').textContent=e.message;});
