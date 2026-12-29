const $=q=>document.querySelector(q), $$=q=>[...document.querySelectorAll(q)]
const icons={
 settings:'M10 2H14L15 5L18 6L20 5L22 9L20 11V13L22 15L20 19L17 18L15 19L14 22H10L9 19L6 18L4 19L2 15L4 13V11L2 9L4 5L7 6L9 5Z M15.5 12A3.5 3.5 0 1 1 8.5 12A3.5 3.5 0 1 1 15.5 12',
 logo:'M2 10v4 M6 6v12 M10 2v20 M14 8v8 M18 4v16 M22 10v4',
 folder:'M2 6Q2 4 4 4H9L11 7H20Q22 7 22 9V18Q22 20 20 20H4Q2 20 2 18Z M3 10H21',
 play:'M7 4L20 12 7 20Z',pause:'M6 4H10V20H6Z M14 4H18V20H14Z',
 next:'M5 5L16 12 5 19Z M18 5H19V19H18Z',prev:'M19 5L8 12 19 19Z M5 5H6V19H5Z',
 shuffle:'M3 6H6C11 6 13 18 18 18H21M18 15L21 18 18 21 M3 18H6Q8 18 10 15 M14 9Q16 6 18 6H21L18 3 M21 6L18 9',
 edit:'M3 21L4 16 17 3Q18 2 19 3L21 5Q22 6 21 7L8 20Z M15 5L19 9 M13 21H21',
 filter:'M3 7H7M11 7H21M3 17H13M17 17H21 M7 5H11V9H7Z M13 15H17V19H13Z',
 search:'M18 10A7.5 7.5 0 1 1 3 10A7.5 7.5 0 1 1 18 10 M16 16L22 22',
 more:'M11 5h1v1h-1zM11 12h1v1h-1zM11 19h1v1h-1z',
 plus:'M4 12H20 M12 4V20',close:'M5 5L19 19M5 19L19 5',back:'M20 12H4L11 5M4 12L11 19',
 up:'M6 15L12 9 18 15',down:'M6 9L12 15 18 9',check:'M4 12L10 18 21 6'
}
const icon=k=>'<svg viewBox="0 0 24 24" stroke="currentColor" stroke-width="'+(k==='logo'?2.6:1.9)+'" stroke-linecap="round" stroke-linejoin="round" fill="'+(['prev','next','play','pause'].includes(k)?'currentColor':'none')+'"><path d="'+icons[k]+'"/></svg>'
$$('[data-i]').forEach(e=>e.innerHTML=icon(e.dataset.i))
const rankNames=()=>[L('Обычный','Common'),L('Необычный','Uncommon'),L('Редкий','Rare'),L('Супер-редкий','Super rare'),L('Ультра-редкий','Ultra rare'),L('Легендарный','Legendary')]
const darkColors=['#aebaca','#52e793','#48acff','#c384ff','#ff6169','#ffca49']
const fieldNames=()=>({title:L('Название','Title'),artist:L('Исполнитель','Artist'),album:L('Альбом','Album'),genre:L('Жанр','Genre'),year:L('Год','Year'),number:L('№ трека','Track number'),composer:L('Композитор','Composer'),comment:L('Комментарий','Comment'),tags:L('Свои теги через запятую','Custom tags, comma separated')})
const esc=s=>String(s??'').replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;').replaceAll('"','&quot;')
const btn=(i,action,label,cls='')=>`<button aria-label="${label}" class="${cls}" onclick="${action}">${icon(i)}</button>`
const button=(title,fn,cls='secondary')=>`<button class="${cls}" onclick="${fn}">${title}</button>`
const badge=(n,fn='',on=false)=>`<${fn?'button':'span'} style="--rank:${palette()[n]}" class="rank ${on?'chosen':''}" ${fn?'onclick="'+fn+'"':''}>${on?'✓ ':''}${rankNames()[n]}</${fn?'button':'span'}>`
const input=(id,label,v='')=>`<label>${label}<input id="${id}" value="${esc(v)}" autocomplete="off"></label>`
const time=ms=>Math.floor((+ms||0)/60000)+':'+String(Math.floor((+ms||0)/1000)%60).padStart(2,'0')
const norm=s=>String(s||'').trim().toLowerCase()
const mix=items=>{
 let a=items.slice()
 for(let i=a.length-1;i>0;i--){let j=Math.floor(Math.random()*(i+1));[a[i],a[j]]=[a[j],a[i]]}
 return a
}
let timer,tracks=[],byId,tree,db,tab=0,detail=-1,filter={},shown=[],current=0,state={},drag=false
function toast(s){clearTimeout(timer);$('#toast').textContent=s;$('#toast').hidden=false;timer=setTimeout(()=>$('#toast').hidden=true,3200)}
function progress(s){$('#progress').hidden=!s;$('#progress').textContent=s}
function modal(title,html){
 $('#overlay').hidden=false
 $('article').innerHTML='<div class="heading"><h3>'+esc(title)+'</h3>'+btn('close','hide()',L('Закрыть','Close'))+'</div>'+html
 $('article').scrollTop=0
}
function hide(){$('#overlay').hidden=true;document.activeElement.blur()}
$('#overlay').onclick=e=>{if(e.target===$('#overlay'))hide()}
function back(){
 if(!$('#overlay').hidden){if($('article .subpage'))settings();else hide()}
 else if(detail>=0)go(tab)
 else if(tab)go(0)
 else if(Object.keys(filter).length){filter={};go(0)}
 else return false
 return true
}
function folderMenu(){
 if(!tracks.length)return Host.folder()
 modal(Host.get('name')||L('Музыка','Music'),'<p>'+L('При смене папки теги и списки сохранятся для каждой папки отдельно.','Each folder keeps its own tags and lists.')+'</p>'+button(L('Обновить библиотеку','Refresh library'),'hide();Host.refresh()','primary')+button(L('Выбрать другую папку','Choose another folder'),'hide();Host.folder()'))
}
function persist(){Host.save('db:'+tree,JSON.stringify(db))}
// Keep only the visible rows and a buffer on either side in the WebView.
function windowed(el,ids,draw,height,empty=''){
 const previous=el.scrollTop
 el.onscroll=null
 if(!ids.length){el.innerHTML=empty;return}
 const pane=document.createElement('div')
 pane.style.height=ids.length*height+'px'
 pane.style.overflow='hidden'
 el.replaceChildren(pane)
 el.scrollTop=previous
 let last=-1
 function paintRows(){
  const start=Math.max(0,Math.floor(el.scrollTop/height)-8)
  if(start===last)return
  last=start
  const stop=Math.min(ids.length,start+Math.ceil(innerHeight/height)+18)
  pane.style.paddingTop=start*height+'px'
  pane.innerHTML=ids.slice(start,stop).map((id,i)=>draw(id,i+start)).join('')
 }
 paintRows()
 el.onscroll=paintRows
}
const collator=new Intl.Collator('ru',{numeric:true})
let sorted=true
function syncIndex(json){
 const snapshot=JSON.parse(json)
 if(!snapshot.some(t=>t._pending))progress('')
 for(const t of snapshot){
  const n=byId.get(t.id)
  if(n==null)continue
  tracks[n]=Object.assign({rank:0},t,db.edits[t.id])
 }
 sorted=false
 display()
 render()
}
function metadata(json){
 const update=JSON.parse(json)
 if(update.folder!==tree)return
 for(const t of update.rows){
  const n=byId.get(t.id)
  if(n==null)continue
  tracks[n]=Object.assign({rank:0},t,db.edits[t.id])
 }
 const finished=update.done===update.total
 progress(finished?'':L('Теги · ','Tags · ')+update.done+' / '+update.total)
 const el=$('#rows')
 const anchor=finished&&tab===0&&el.scrollTop>0?shown[Math.floor(el.scrollTop/68)]:null
 if(finished)sorted=false
 display()
 if(tab===0&&!Object.keys(filter).length&&!finished){
  for(const row of $$('#rows [data-n]')){
   const t=tracks[+row.dataset.n]
   row.querySelector('b').textContent=t.title
   row.querySelector('small').textContent=t.artist||L('Без исполнителя','Unknown artist')
   row.querySelector('time').textContent=t._pending?'–:––':time(t.ms)
  }
 }else render()
 if(anchor!=null&&shown.includes(anchor))el.scrollTop=shown.indexOf(anchor)*68+el.scrollTop%68
 if(!$('#overlay').hidden&&$('#picks'))pickRows()
}

function loaded(old){
 progress('');tree=Host.get('tree')
 if(old&&old!==tree)Host.control('stop',0)
 db=JSON.parse(Host.get('db:'+tree)||'{"edits":{},"lists":[],"mixes":[]}')
 tracks=JSON.parse(Host.get('tracks')||'[]').map(t=>Object.assign({rank:0},t,db.edits[t.id]))
 tracks.sort((a,b)=>collator.compare(a.title,b.title));sorted=true
 byId=new Map(tracks.map((t,i)=>[t.id,i]))
 $('#folderName').textContent=Host.get('name')
 $('#welcome').hidden=!!tracks.length
 for(let q of ['#deck','nav','#tools','#rows'])$(q).hidden=!tracks.length
 legend()
 current=byId.get(state.id)??0;filter={};go(0);display()
 if(tracks.some(t=>t._pending)){
  progress(L('Чтение тегов…','Reading tags…'))
  if(old===undefined)Host.resumeIndex?.()
 }
}
function display(){
 let t=tracks[current];if(!t)return
 $('#now').innerHTML='<h2>'+esc(t.title)+'</h2><p>'+esc(t.artist||L('Без исполнителя','Unknown artist'))+'</p>'
 $('#play').innerHTML=icon(state.on?'pause':'play')
}
function tick(){
 if(!tracks.length||drag)return
 const prev=state
 state=JSON.parse(Host.state())
 if(state.id!==prev.id||state.on!==prev.on){
  current=byId.get(state.id)??current;display()
  $$('.row[data-n]').forEach(e=>e.classList.toggle('playing',+e.dataset.n===current))
 }
 let ms=state.ms||tracks[current].ms||0,seek=$('#seek')
 seek.value=ms?(state.pos||0)*1000/ms:0
 seek.style.setProperty('--p',seek.value/10+'%')
 $('#pos').textContent=time(state.pos);$('#duration').textContent=time(ms)
}
$('#seek').oninput=e=>{drag=true;e.target.style.setProperty('--p',e.target.value/10+'%');$('#pos').textContent=time(e.target.value*state.ms/1000)}
$('#seek').onchange=e=>{Host.control('seek',Math.floor(e.target.value*state.ms/1000)||0);drag=false}
$('#seek').onpointercancel=()=>drag=false
function start(ids,n=0){
 if(!ids.length)return toast(L('Нет подходящих треков','No matching tracks'))
 Host.play(JSON.stringify(ids.map(i=>{let {id,title,artist}=tracks[i];return {id,title,artist}})),n)
}
function control(cmd){
 if(state.id)return Host.control(cmd,0)
 if(tab===2&&detail>=0)return run(detail)
 let ids=shown.length?shown:tracks.map((_,i)=>i),n=Math.max(0,ids.indexOf(current))
 start(ids,(n+ids.length+(cmd==='prev'?-1:cmd==='next'?1:0))%ids.length)
}
function shuffleNow(){start(mix(tab&&detail<0?tracks.map((_,i)=>i):shown))}
const searchKeys=Object.keys(fieldNames())
function matches(t,f){
 if(f.ranks?.length&&!f.ranks.includes(t.rank))return false
 if(f.q&&!norm(searchKeys.map(k=>t[k]).join(' ')+' '+t.file).includes(norm(f.q)))return false
 for(let key of ['genre','artist','album','year','tags']){
  if(f[key]&&!valuesFor(t,key).some(s=>norm(s)===norm(f[key])))return false
 }
 return true
}
function filtered(f){
 let a=tracks.map((_,i)=>i).filter(i=>matches(tracks[i],f))
 if(!sorted&&(!f.order||f.order==='rank'))a.sort((i,j)=>collator.compare(tracks[i].title,tracks[j].title))
 if(f.order==='rank')a.sort((i,j)=>tracks[j].rank-tracks[i].rank)
 if(f.order==='artist')a.sort((i,j)=>norm(tracks[i].artist).localeCompare(norm(tracks[j].artist),'ru'))
 if(f.order==='number')a.sort((i,j)=>(parseInt(tracks[i].number)||0)-(parseInt(tracks[j].number)||0))
 return a
}
function items(){return tab===1?db.lists:db.mixes}
function members(list){return list.ids?list.ids.map(id=>byId.get(id)).filter(i=>i!=null):filtered(list.filter)}
function go(n,d=-1){hide();tab=n;detail=d;$('#rows').scrollTop=0;render()}
function render(){
 $$('nav button').forEach((el,i)=>el.classList.toggle('active',i===tab))
 let tools=$('#tools'),rows=$('#rows')
 if(tab&&detail<0){
  rows.onscroll=null;shown=[]
  tools.innerHTML='<span>'+(tab===1?L('Свой порядок','Custom order'):L('Случайный порядок','Shuffle mode'))+'</span>'+btn('plus',tab===1?'newList()':'filters(true)',L('Создать','Create'))
  rows.innerHTML=items().map((l,i)=>`<div class="row"><button class="info" onclick="go(tab,${i})"><b>${esc(l.name)}</b><small>${L('Треков · ','Tracks · ')}${members(l).length}</small></button>${btn('play','run('+i+')',L('Играть','Play'))}${btn('more','manage('+i+')',L('Настроить','Manage'))}</div>`).join('')||'<div class="empty"><p>'+(tab===1?L('Добавляйте треки и меняйте их порядок стрелками.','Add tracks and use the arrows to change their order.'):L('Выберите ранги и теги. При каждом запуске треки перемешиваются.','Choose ranks and tags. Tracks shuffle each time you play.'))+'</p>'+button(tab===1?L('Создать плейлист','Create playlist'):L('Создать подборку','Create mix'),tab===1?'newList()':'filters(true)','primary')+'</div>'
  return
 }
 if(tab){
  let l=items()[detail];shown=members(l)
  tools.innerHTML=btn('back','go(tab)',L('Назад','Back'))+'<span class="cut">'+esc(l.name)+'</span>'+btn(tab===1?'plus':'edit',tab===1?'picker()':'filters(true,detail)',L('Изменить','Edit'))+btn(tab===1?'play':'shuffle','run(detail)',L('Запустить','Play'))
 }else{
  shown=filtered(filter)
  tools.innerHTML='<span>'+L('Треков · ','Tracks · ')+shown.length+'</span>'+btn('search','searchBox()',L('Поиск','Search'),filter.q?'lit':'')+btn('filter','filters(false)',L('Фильтры','Filters'),Object.keys(filter).length?'lit':'')+btn('plus','saveSelection()',L('Сохранить список','Save list'))
 }
 windowed(rows,shown,(n,j)=>{
  let t=tracks[n]
  return `<div class="row ${tab===1?'ordered':''} ${n===current?'playing':''}" data-n="${n}" style="${tint(t.rank)}"><button class="info" onclick="playRow(${j})"><b>${esc(t.title)}</b><small>${esc(t.artist||L('Без исполнителя','Unknown artist'))}</small></button>
  ${badge(t.rank,'rate('+n+')')}${tab===1?btn('up','move('+j+',-1)',L('Выше','Move up'))+btn('down','move('+j+',1)',L('Ниже','Move down')):'<time>'+(t._pending?'–:––':time(t.ms))+'</time>'}
  ${btn('more','options('+n+')',L('Действия','Actions'))}</div>`
 },tab===1?90:68,'<p class="empty">'+L('Нет треков','No tracks')+'</p>')
}
function playRow(j){if(tab===2)start([shown[j],...mix(shown.filter((_,k)=>k!==j))]);else start(shown,j)}
function run(i){let a=members(items()[i]);start(tab===2?mix(a):a)}
function options(n){
 modal(tracks[n].title,button(L('Теги и ранг','Tags and rank'),'edit('+n+')','primary')+button(L('В плейлист','Add to playlist'),'addTo('+n+')')+(tab===1?button(L('Убрать из плейлиста','Remove from playlist'),'removeTrack('+n+')','danger'):''))
}
function commit(n,changes){
 let t=tracks[n]
 db.edits[t.id]=Object.assign(db.edits[t.id]||{},changes)
 Object.assign(t,changes);persist();hide();display();render()
}
function choices(fn,selected){return '<div class="ranks">'+[5,4,3,2,1,0].map(i=>badge(i,fn+'('+i+')',selected.includes(i))).join('')+'</div>'}
let editing,rank
function rate(n){editing=n;modal(tracks[n].title,choices('setRank',[tracks[n].rank]))}
function setRank(r){commit(editing,{rank:r})}
function chooseRank(r){rank=r;$('#choice').innerHTML=choices('chooseRank',[rank])}
function edit(n){
 if(tracks[n]._pending){
  editing=n
  modal(tracks[n].title,'<p id="waiting">'+L('Чтение тегов…','Reading tags…')+'</p>')
  Host.inspectTrack(tracks[n].id,tracks[n].file)
  return
 }
 editing=n;let t=tracks[n];rank=t.rank
 modal(L('Теги и ранг','Tags and rank'),'<p style="overflow-wrap:anywhere">'+esc(t.file)+'</p><div id="choice"></div>'+Object.entries(fieldNames()).map(([k,v])=>input(k,v,t[k])).join('')+button(L('Сохранить в библиотеке','Save to library'),'saveEdit(false)','primary')+button(L('Сохранить и создать копию файла','Save and export a copy'),'saveEdit(true)')+'<p>'+L('Оригинал останется без изменений. Ранг и свои теги хранятся только в библиотеке.','The original file stays unchanged. Rank and custom tags are saved in the library only.')+'</p>')
 chooseRank(rank)
}
function inspected(json){
 const t=JSON.parse(json),n=byId.get(t.id)
 if(n==null||editing!==n||$('#overlay').hidden||!$('#waiting'))return
 if(tracks[n]._pending)tracks[n]=Object.assign({rank:0},t,db.edits[t.id])
 edit(n)
}
function saveEdit(copy){
 let changes={rank}
 for(let k in fieldNames())changes[k]=$('#'+k).value.trim()
 if(!changes.title)return toast(L('Укажите название','Enter a title'))
 commit(editing,changes)
 if(copy)Host.copy(JSON.stringify(tracks[editing]))
}

function searchBox(){
 modal(L('Поиск','Search'),input('query',L('Название, исполнитель, файл или тег','Title, artist, file or tag'),filter.q)+button(L('Найти','Search'),'searchNow()','primary')+button(L('Очистить','Clear'),'delete filter.q;go(0)'))
 $('#query').focus();$('#query').onkeydown=e=>{if(e.key==='Enter')searchNow()}
}
function searchNow(){
 const q=$('#query').value.trim()
 if(q)filter.q=q;else delete filter.q
 go(0)
}
let selected=[]
function valuesFor(t,key){
 const val=String(t[key]||'').trim()
 if(key==='year')return [val.match(/^\d{4}/)?.[0]||val]
 return val.split(key==='tags'?/,/:/;/).map(s=>s.trim())
}
function toggleRank(i){
 selected=selected.includes(i)?selected.filter(v=>v!==i):selected.concat(i)
 $('#choice').innerHTML=choices('toggleRank',selected)
}
function filters(asMix,index=-1){
 let obj=db.mixes[index],f=obj?obj.filter:filter
 selected=(f.ranks||[]).slice()
 let html=asMix?input('name',L('Название подборки','Mix name'),obj?.name):''
 html+='<p>'+L('Ранги · если ничего не выбрано, подходят все','Ranks · leave blank to include all')+'</p><div id="choice">'+choices('toggleRank',selected)+'</div>'+input('query',L('Поиск по тексту','Text search'),f.q)
 for(let k of ['genre','year','artist','album','tags']){
  let values=[...new Set(tracks.flatMap(t=>valuesFor(t,k)).filter(Boolean))].sort()
  if(f[k]&&!values.includes(f[k]))values.unshift(f[k])
  if(!values.length)continue
  html+='<label>'+(k==='tags'?L('Свои теги','Custom tags'):fieldNames()[k])+'<select id="'+k+'"><option value="">'+L('Все','All')+'</option>'+values.map(v=>'<option '+(f[k]===v?'selected':'')+'>'+esc(v)+'</option>').join('')+'</select></label>'
 }
 if(!asMix)html+='<label>'+L('Порядок','Sort by')+'<select id="order"><option value="">'+L('По названию','Title')+'</option><option value="rank">'+L('По рангу','Rank')+'</option><option value="artist">'+L('По исполнителю','Artist')+'</option><option value="number">'+L('По номеру трека','Track number')+'</option></select></label>'
 modal(asMix?L('Подборка','Mix'):L('Фильтры','Filters'),html+button(asMix?L('Сохранить подборку','Save mix'):L('Применить','Apply'),'applyFilters('+asMix+','+index+')','primary')+(asMix?'':button(L('Сбросить всё','Reset all'),'filter={};go(0)')))
 if(!asMix)$('#order').value=f.order||''
}
function applyFilters(asMix,index){
 let f={}
 if(selected.length)f.ranks=selected.slice()
 let q=$('#query').value.trim();if(q)f.q=q
 $$('article select').forEach(el=>{if(el.value)f[el.id]=el.value})
 if(!asMix){filter=f;go(0);return}
 let name=$('#name').value.trim()
 if(!name)return toast(L('Введите название','Enter a name'))
 if(index<0)index=db.mixes.length
 db.mixes[index]={name,filter:f};persist();go(2,index)
}
function saveSelection(){
 modal(L('Сохранить выбор','Save selection'),button(L('Плейлист из треков · ','Playlist from tracks · ')+shown.length,'newList(shown)','primary')+button(L('Подборка по фильтрам','Mix from filters'),'filters(true)'))
}
let initial=[]
function newList(ids=[]){
 initial=ids.slice()
 modal(L('Новый плейлист','New playlist'),input('name',L('Название','Title'))+button(L('Создать','Create'),'createList()','primary'))
}
function createList(){
 let name=$('#name').value.trim()
 if(!name)return toast(L('Введите название','Enter a name'))
 db.lists.push({name,ids:initial.map(i=>tracks[i].id)})
 persist();go(1,db.lists.length-1)
 if(!initial.length)picker()
}
function picker(){
 modal(L('Добавить треки','Add tracks'),input('query',L('Поиск','Search'))+'<div id="picks"></div>'+button(L('Готово','Done'),'hide()','primary'))
 $('#query').oninput=pickRows;pickRows()
}
function pickRows(){
 let ids=new Set(db.lists[detail].ids)
 windowed($('#picks'),filtered({q:$('#query').value}),n=>'<div class="row track" style="'+tint(tracks[n].rank)+'"><button class="info" onclick="pick('+n+')"><b>'+esc(tracks[n].title)+'</b><small>'+esc(tracks[n].artist)+'</small></button>'+badge(tracks[n].rank)+btn(ids.has(tracks[n].id)?'check':'plus','pick('+n+')',L('Выбрать','Select'))+'</div>',68)
}
function pick(n){
 let ids=db.lists[detail].ids,id=tracks[n].id,i=ids.indexOf(id)
 if(i<0)ids.push(id);else ids.splice(i,1)
 persist();pickRows();render()
}
function addTo(n){
 modal(L('В плейлист','Add to playlist'),button(L('Новый плейлист','New playlist'),'newList(['+n+'])','primary')+db.lists.map((l,i)=>button(esc(l.name),'appendTrack('+n+','+i+')')).join(''))
}
function appendTrack(n,i){
 let ids=db.lists[i].ids,id=tracks[n].id
 if(ids.includes(id))return toast(L('Уже в плейлисте','Already in playlist'))
 ids.push(id);persist();hide();render();toast(L('Добавлено','Added'))
}
function removeTrack(n){
 let l=db.lists[detail];l.ids=l.ids.filter(id=>id!==tracks[n].id)
 persist();hide();render()
}
function move(j,d){
 if(shown[j+d]==null)return
 let a=db.lists[detail].ids,i=a.indexOf(tracks[shown[j]].id),k=a.indexOf(tracks[shown[j+d]].id)
 ;[a[i],a[k]]=[a[k],a[i]];persist();render()
}
function manage(i){
 modal(items()[i].name,(tab===2?button(L('Изменить условия','Edit filters'),'filters(true,'+i+')'):input('name',L('Название','Title'),items()[i].name)+button(L('Переименовать','Rename'),'renameList('+i+')'))+button(L('Удалить','Delete'),'confirmDelete('+i+')','danger'))
}
function renameList(i){
 let s=$('#name').value.trim();if(!s)return toast(L('Введите название','Enter a name'))
 items()[i].name=s;persist();go(tab)
}
function confirmDelete(i){
 modal(L('Удалить ','Delete ')+'«'+items()[i].name+'»?','<p>'+L('Аудиофайлы останутся на устройстве.','Audio files will stay on your device.')+'</p>'+button(L('Удалить','Delete'),'items().splice('+i+',1);persist();go(tab)','danger'))
}
localize();loaded();tick();setInterval(tick,400)
