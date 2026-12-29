let language=Host.get('language')||'ru',theme=Host.get('theme')||'dark'
const L=(ru,en)=>language==='en'?en:ru
const version=Host.version?.()||'1.2'
const eq=JSON.parse(Host.get('eq')||'{"on":false,"levels":[0,0,0,0,0]}')
const palette=()=>theme==='light'?['#445267','#087538','#005dbb','#7224ad','#b3182b','#875000']:darkColors
const tint=n=>'--tone:'+darkColors[n]+';--edge:'+palette()[n]
document.documentElement.dataset.theme=theme
function legend(){$('#legend').innerHTML=[5,4,3,2,1,0].map(n=>badge(n)).join('')}
function localize(){
 document.documentElement.lang=language
 const labels={folder:L('Папка','Folder'),settings:L('Настройки','Settings'),shuffle:L('Перемешать','Shuffle'),prev:L('Предыдущий','Previous'),next:L('Следующий','Next'),edit:L('Изменить теги','Edit tags')}
 $$('button[data-i]').forEach(el=>el.setAttribute('aria-label',labels[el.dataset.i]))
 $('#seek').setAttribute('aria-label',L('Позиция','Seek'))
 $('#play').setAttribute('aria-label',L('Воспроизведение или пауза','Play or pause'))
 $('#welcome h1').textContent=L('Ваша музыка','Your music')
 $('#welcome p').innerHTML=L('Выберите папку с аудиофайлами.<br>RMP прочитает теги и добавит треки<br>из всех вложенных папок.','Select your music folder.<br>RMP reads the tags and adds tracks<br>from all subfolders.')
 $('#welcome button').textContent=L('Выбрать папку','Choose folder')
 $$('nav button').forEach((el,i)=>el.textContent=L(['Треки','Плейлисты','Подборки'],['Tracks','Playlists','Mixes'])[i])
}
function preference(key,val){
 Host.save(key,val)
 if(key==='language'){language=val;localize()}
 else {theme=val;document.documentElement.dataset.theme=val;paint()}
 legend();render();display();settings()
}
function group(key,options,chosen){
 return '<div class="segments">'+Object.entries(options).map(([v,label])=>
  `<button aria-pressed="${v===chosen}" onclick="preference('${key}','${v}')">${label}</button>`).join('')+'</div>'
}
function settings(){
 modal(L('Настройки','Settings'),
  '<h4>'+L('Язык','Language')+'</h4>'+group('language',{ru:'Русский',en:'English'},language)+
  '<h4>'+L('Тема','Theme')+'</h4>'+group('theme',{dark:L('Тёмная','Dark'),gray:L('Серая','Gray'),light:L('Светлая','Light')},theme)+
  '<button class="pref" onclick="equalizer()">'+icon('filter')+L('Эквалайзер','Equalizer')+'<small>'+(eq.on?L('Вкл.','On'):L('Выкл.','Off'))+'</small>›</button>'+
  '<button class="pref" onclick="about()">'+icon('logo')+L('О приложении','About')+'<small>'+L('Версия ','Version ')+version+'</small>›</button>')
}
function subpage(title,content){
 modal(title,'<div class="subpage">'+content+'</div>')
 $('.heading').insertAdjacentHTML('afterbegin',btn('back','settings()',L('Назад','Back')))
}
function about(){
 let sections=[
 [L('Библиотека','Library'),L('Нажмите на папку вверху и выберите каталог с музыкой. После добавления файлов нажмите «Обновить библиотеку» в том же меню.','Tap the folder at the top and select your music directory. After adding files, use Refresh library in the same menu.')],
 [L('Ранги и теги','Ranks and tags'),L('Нажмите на цветную плашку, чтобы задать ранг. Через меню ⋮ откройте «Теги и ранг». Свои теги разделяйте запятыми. Можно сохранить правки в библиотеке или записать стандартные теги в копию файла. Ранги и свои теги остаются в RMP.','Tap a colored badge to set a rank. Open Tags and rank from the ⋮ menu. Separate custom tags with commas. Save changes in your library or write standard tags to a copy of the file. Ranks and custom tags stay in RMP.')],
 [L('Плейлисты','Playlists'),L('В разделе «Треки» выберите фильтры, затем нажмите + и сохраните плейлист. Откройте его и меняйте порядок стрелками.','In Tracks, filter your music, then tap + to save a playlist. Open it and use the arrows to reorder tracks.')],
 [L('Подборки','Mixes'),L('В разделе «Подборки» нажмите +, задайте ранги и теги. RMP выбирает подходящие треки из библиотеки и перемешивает их при каждом запуске подборки.','Tap + in Mixes and choose ranks and tags. RMP finds matching tracks in your library and shuffles them each time you start the mix.')],
 [L('Звук','Sound'),L('Включите эквалайзер в настройках. Регуляторы сверху вниз меняют звук от низких частот к высоким. Чтобы вернуть исходный звук, выключите эффект.','Enable the equalizer in Settings. The sliders run from bass at the top to treble at the bottom. Switch the effect off to hear the original sound.')]
 ]
 subpage(L('О приложении','About'),'<b>RMP · Ranking Music Playlist</b><p>'+L('Версия ','Version ')+version+'</p>'+sections.map(([t,p])=>'<h4>'+t+'</h4><p>'+p+'</p>').join(''))
}
function eqNote(){
 let el=$('#eqNote');if(!el)return
 let status=Host.equalizer?.()||'idle'
 el.textContent=!eq.on?L('Эффект выключен','Effect off'):status==='active'?L('Эффект включён','Effect active'):status==='unavailable'?L('Эквалайзер недоступен на этом устройстве.','Equalizer unavailable on this device.'):L('Настройки применятся при воспроизведении.','Settings will apply during playback.')
}
function saveEq(){Host.save('eq',JSON.stringify(eq));eqNote()}
function adjust(i,el){
 eq.levels[i]=Number(el.value)
 el.nextElementSibling.textContent=(el.value>0?'+':'')+el.value
 el.style.setProperty('--p',(eq.levels[i]+12)/24*100+'%')
 saveEq()
}
function equalizer(){
 subpage(L('Эквалайзер','Equalizer'),
  '<label class="enable">'+L('Включить','Enable')+'<input type="checkbox" '+(eq.on?'checked':'')+' onchange="eq.on=this.checked;saveEq()"></label>'+
  '<p id="eqNote"></p>'+[60,230,910,3600,14000].map((f,i)=>{
   let v=eq.levels[i]
   return `<label class="band">${f>=1000?f/1000+'k':f} ${L('Гц','Hz')}<input type="range" min="-12" max="12" value="${v}" style="--p:${(v+12)/24*100}%" oninput="adjust(${i},this)"><output>${v>0?'+':''}${v}</output> ${L('дБ','dB')}</label>`
  }).join('')+button(L('Сбросить уровни','Reset levels'),'eq.levels.fill(0);saveEq();equalizer()'))
 eqNote()
}
setInterval(eqNote,750)
