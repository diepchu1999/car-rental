(function(){
"use strict";
const ico=(name,size=18)=>window.Ares.icon(name,size);
const esc=value=>String(value).replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));
const q=new URLSearchParams(location.search);
const cars=[
  {id:"vios",name:"Toyota Vios",make:"Toyota",model:"Vios",gear:"auto",fuel:"petrol",seats:5,branch:"district",distance:1.2,price:1870000,unsecured:false},
  {id:"vf5",name:"VinFast VF 5",make:"VinFast",model:"VF 5",gear:"auto",fuel:"electric",seats:5,branch:"district",distance:1.2,price:1650000,unsecured:true},
  {id:"accent",name:"Hyundai Accent",make:"Hyundai",model:"Accent",gear:"manual",fuel:"petrol",seats:5,branch:"north",distance:3.8,price:1540000,unsecured:false}
];
const branches={
  district:{name:"Chi nhánh Quận 1",area:"Quận 1",address:"12 Nguyễn Huệ, Quận 1, TP. Hồ Chí Minh"},
  north:{name:"Chi nhánh Bình Thạnh",area:"Bình Thạnh",address:"35 Xô Viết Nghệ Tĩnh, Bình Thạnh, TP. Hồ Chí Minh"}
};
const seatNames={"4":"4 chỗ","5":"5 chỗ","7":"7 chỗ","16":"16 chỗ"};
const gearNames={auto:"Số tự động",manual:"Số sàn"};
const fuelNames={petrol:"Xăng",electric:"Điện",hybrid:"Hybrid",diesel:"Dầu diesel"};
const sortNames={near:"Gần nhất",price:"Giá thấp đến cao"};
const weekday=["CN","T2","T3","T4","T5","T6","T7"];
const defaultStart="2026-12-18", defaultEnd="2026-12-20";
const validDate=v=> /^\d{4}-\d{2}-\d{2}$/.test(v||"")&& !isNaN(Date.parse(v+"T12:00:00Z")) && new Date(v+"T12:00:00Z").toISOString().slice(0,10)===v;
const validTime=v=>/^([01]\d|2[0-3]):[0-5]\d$/.test(v||"");
const mode=(q.get("state")==="hourly" || (q.get("mode")==="hourly" && q.get("state")!=="daily"))?"hourly":"daily";
const allowed=(items,value,defaultValue="")=>Object.hasOwn(items,value)?value:defaultValue;
const filters={
  seats:allowed(seatNames,q.get("seats")), gear:allowed(gearNames,q.get("gear")),fuel:allowed(fuelNames,q.get("fuel")),
  make:(q.get("make")||"").slice(0,80),model:(q.get("model")||"").slice(0,80),
  unsecured:q.get("unsecured")==="yes"?"yes":"",sort:allowed(sortNames,q.get("sort"),"near"),
  radius:numberTerm("radius"),min:numberTerm("min"),max:numberTerm("max")
};
function numberTerm(key){const value=q.get(key)||"";return /^\d{1,12}(?:\.\d{1,3})?$/.test(value)?value:""}
const trip={
  mode, point:allowed(branches,q.get("point"),"district"),
  start:validDate(q.get("start"))?q.get("start"):defaultStart,
  end:validDate(q.get("end"))?q.get("end"):mode==="hourly"?defaultStart:defaultEnd,
  from:validTime(q.get("from"))?q.get("from"):"08:00",until:validTime(q.get("until"))?q.get("until"):mode==="hourly"?"12:00":"08:00"
};
const pick=q.get("pick")==="end"?"end":"start";
let displayMonth=new Date(trip[pick]+"T12:00:00Z");
function link(page,state,extra={}){
  const params=new URLSearchParams({state});
  for(const [k,v] of Object.entries({...trip,...filters,...extra})) if(v!=="" && v!=null)params.set(k,v);
  if(q.get("auth")==="member")params.set("auth","member");
  return page+".html?"+params;
}
function dayLabel(iso){const d=new Date(iso+"T12:00:00Z");return `${weekday[d.getUTCDay()]} ${iso.slice(8)}/${iso.slice(5,7)}`;}
function buttonLink(url,label,cls="btn",more=""){return `<a class="${cls}" href="${esc(url)}" ${more}>${label}</a>`}
function selectField(name,label,items){
  const opts=Object.entries(items).map(([k,v])=>`<option value="${k}"${filters[name]===k?" selected":""}>${v}</option>`).join("");
  return `<label>${label}<select name="${name}"><option value="">Tất cả</option>${opts}</select></label>`;
}
function field(name,label,type="text"){return `<label>${label}<input name="${name}" type="${type}" value="${esc(filters[name])}" ${type==="number"?'min="0" step="any"':""}></label>`}
function matchingCars(){
  const norm=v=>v.toLocaleLowerCase("vi").trim();
  return cars.filter(c=>(!filters.seats||c.seats===Number(filters.seats))&&(!filters.gear||c.gear===filters.gear)&&(!filters.fuel||c.fuel===filters.fuel)
   &&(!filters.unsecured||c.unsecured)&&norm(c.make).includes(norm(filters.make))&&norm(c.model).includes(norm(filters.model))
   &&(!filters.min||c.price>=Number(filters.min))&&(!filters.max||c.price<=Number(filters.max))&&(!filters.radius||c.distance<=Number(filters.radius)))
  .sort((a,b)=>filters.sort==="price"?a.price-b.price:a.distance-b.distance);
}
function sampled(){return trip.mode==="daily" && trip.start===defaultStart && trip.end===defaultEnd && trip.from==="08:00" && trip.until==="08:00" && trip.point==="district";}
function filterPanel(){
  const active=Object.entries(filters).filter(([k,v])=>v!==""&&k!=="sort").length;
  return `<details class="sx-tools"><summary>${ico("filter")} Bộ lọc${active?" ("+active+")":""} ${ico("chevron-down",15)}</summary>
    <div class="sx-toolbody"><div class="sx-filterfields">
      ${selectField("seats","Số chỗ",seatNames)}${selectField("gear","Hộp số",gearNames)}${selectField("fuel","Nhiên liệu",fuelNames)}
      ${field("make","Hãng xe")}${field("model","Dòng xe")}${field("radius","Bán kính (km)","number")}
      ${field("min","Tiền thuê từ (đ)","number")}${field("max","Tiền thuê đến (đ)","number")}
    </div><label class="sx-check"><input type="checkbox" name="unsecured" value="yes" ${filters.unsecured?"checked":""}> Chỉ xe miễn thế chấp</label>
    <button class="btn" data-sx-apply type="button">Áp dụng bộ lọc</button></div></details>`;
}
function chip(label,key,value){
  const on=filters[key]===value;
  return `<button type="button" class="sx-chip" data-sx-chip="${key}" data-value="${value}" aria-pressed="${on}">${label}${on?ico("x",13):""}</button>`;
}
function mapSvg(){return `<svg aria-hidden="true" class="sx-map-art" xmlns="http://www.w3.org/2000/svg" viewBox="0 0 540 460" preserveAspectRatio="xMidYMid slice">
  <defs><pattern id="sx-blocks" width="34" height="25" patternTransform="rotate(-26)" patternUnits="userSpaceOnUse"><rect width="34" height="25" fill="#e7e8dc"/><rect x="3" y="3" width="26" height="17" rx="2" fill="#dadfd3"/></pattern></defs>
  <rect width="540" height="460" fill="url(#sx-blocks)"/>
  <path d="m32 44 110 12 24 58-102 37-55-61Zm313-17 82 28 21 43-65 28-36-50ZM66 321l108-41 35 52-126 43Zm317 49 91-38 88 38v41l-145 13Z" fill="#c0d4b8"/>
  <g fill="none" stroke="#fffef7" stroke-width="7" stroke-linejoin="round"><path d="m-26 54 149 60 87-4 98 28 91-48 152-16M-30 159l174-12 61 36 103-22 118-40 137 36M-15 264l135-46 104 35 119-20 119-59 95 26M-18 359l113-45 121-38 102 39 127-38 120-29M-12 411l95-42 135 22 131-45 223 20"/>
  <path d="m80-12 13 99 58 80-6 101-35 87 75 124M186-8l30 81-17 107 33 92 3 85 43 132M322-13l-11 104 33 78-5 88 27 103-10 115M470-9l-19 96 39 86-34 101 44 88 5 114M-8 215l151-19 113-57 84-35 105 25 107-24"/></g>
  <path d="M538-16C431 49 528 99 436 168s-124 74-90 126 136 63 93 187" fill="none" stroke="#a4ccca" stroke-width="43"/>
  <g fill="none" stroke="#f7edcb" stroke-width="12"><path d="M-10 407 108 344 208 306 290 263 377 246 472 261 562 300M-10 102l100 28 94-5 79 49 75 8 68-15 87-30 65 6M228 472l19-105-27-106 40-80 14-105-25-92"/></g>
  <g fill="#63746b" font-family="sans-serif" font-size="10" font-weight="600" letter-spacing="2"><text x="65" y="139">QUẬN 3</text><text x="206" y="274">QUẬN 1</text><text x="324" y="116">BÌNH THẠNH</text><text x="119" y="385">QUẬN 4</text></g></svg>`}
function cityMap(usage,showPins=[]){
  const isHome=usage==="home";
  const names=isHome?Object.keys(branches):showPins;
  const selected=isHome?trip.point:names[0];
  return `<figure class="sx-map" data-sx-map="${usage}"><div class="sx-map-content">${mapSvg()}${names.map(id=>`<button type="button" data-sx-pin="${id}" class="sx-pin sx-pin-${id}" aria-pressed="${id===selected}">${ico("map-pin",16)}${branches[id].name}</button>`).join("")}</div>
    <div class="sx-map-zoom"><button type="button" aria-label="Phóng to" data-sx-zoom="in">${ico("plus",16)}</button><button type="button" aria-label="Thu nhỏ" data-sx-zoom="out">${ico("minus",16)}</button></div>
    <figcaption>Sơ đồ minh hoạ</figcaption></figure>`;
}
function calendarBody(){
  const year=displayMonth.getUTCFullYear(),m=displayMonth.getUTCMonth();
  const first=new Date(Date.UTC(year,m,1)), last=new Date(Date.UTC(year,m+1,0));
  const blanks=(first.getUTCDay()+6)%7;
  const weekdays=["T2","T3","T4","T5","T6","T7","CN"].map(x=>`<span>${x}</span>`).join("");
  const cells=Array.from({length:last.getUTCDate()},(_,i)=>{
    const iso=`${year}-${String(m+1).padStart(2,"0")}-${String(i+1).padStart(2,"0")}`;
    return `<button type="button" data-sx-date="${iso}" aria-label="Ngày ${i+1} tháng ${m+1} năm ${year}" aria-pressed="${iso===trip[pick]}" class="${iso>trip.start&&iso<trip.end?"sx-range":""}">${i+1}</button>`;
  }).join("");
  return `<div class="sx-cal-top"><button type="button" data-sx-month="-1" aria-label="Tháng trước">${ico("chevron-left",16)}</button><strong>Tháng ${m+1}, ${year}</strong><button type="button" aria-label="Tháng sau" data-sx-month="1">${ico("chevron-right",16)}</button></div>
    <div class="sx-cal-grid">${weekdays}${"<span></span>".repeat(blanks)}${cells}</div>`;
}
function ticketTime(label,key,hourKey){
  return `<div class="sx-timecell"><span class="sx-fieldkey">${label}</span><label class="sx-time-wrap">
      <span class="sx-clockface" aria-hidden="true">${trip[hourKey]}</span>
      <input type="time" aria-label="${key==="start"?"Giờ nhận xe":"Giờ trả xe"}" value="${trip[hourKey]}" data-sx-time="${hourKey}">
      </label>${buttonLink(link("home","calendar",{pick:key})+"#sx-calendar",dayLabel(trip[key])+ico("calendar",15),"sx-date-link",`aria-label="${key==="start"?"Ngày nhận xe":"Ngày trả xe"} ${dayLabel(trip[key])}" data-sx-date-link="${key}"`)}</div>`;
}
function homeSheet(state){
  const calendar=state==="calendar",map=state==="map";
  const hourly=trip.mode==="hourly";
  return `<div class="sx-stage ${calendar||map?"sx-stage-open":""}"><div class="sx-photo"><img src="assets/pho-viet.webp" srcset="assets/pho-viet-nho.webp 800w, assets/pho-viet.webp 1500w" sizes="(max-width: 650px) 100vw, 65vw" alt="Ô tô trên một con phố Việt Nam" fetchpriority="high"></div>
  <form class="sx-ticket" data-sx-form="home" id="phieu-tim">
    <header class="sx-ticket-head"><h1>Tìm xe tự lái</h1><p>Nhận và trả xe tại chi nhánh</p></header>
    <nav class="sx-mode" aria-label="Gói thuê">${buttonLink(link("home","daily",{mode:"daily",end:hourly?defaultEnd:trip.end,until:hourly?"08:00":trip.until}),"Theo ngày","sx-tab",hourly?"":'aria-current="true"')}${buttonLink(link("home","hourly",{mode:"hourly",end:trip.start,until:"12:00"}),"Theo giờ","sx-tab",hourly?'aria-current="true"':"")}</nav>
    <div class="sx-location"><span class="sx-fieldkey">Điểm tìm xe</span><strong class="sx-placename">${ico("map-pin",23)} <span data-sx-area>${branches[trip.point].area}, TP. Hồ Chí Minh</span></strong>
    <div class="sx-location-actions"><button type="button" data-sx-locate>${ico("navigation",15)} Dùng vị trí hiện tại</button>${buttonLink(link("home",map?trip.mode:"map")+"#phieu-tim",ico("map",15)+" Chọn trên bản đồ","sx-location-link")}</div><p data-sx-location-status role="status"></p></div>
    ${map?`<section class="sx-pickmap" aria-label="Chọn điểm trên bản đồ mẫu">${cityMap("home")}<button class="btn" type="button" data-sx-accept-pin>Chọn điểm này</button></section>`:""}
    <div class="sx-period">${ticketTime("Nhận xe","start","from")}${ticketTime("Trả xe","end","until")}</div>
    ${calendar?`<section class="sx-calendar" id="sx-calendar" aria-label="Lịch chọn ngày"><div class="sx-calendar-title"><h2>${pick==="start"?"Chọn ngày nhận xe":"Chọn ngày trả xe"}</h2>${buttonLink(link("home",trip.mode),ico("x"),"sx-close",'aria-label="Đóng lịch"')}</div><div data-sx-calendar>${calendarBody()}</div></section>`:""}
    <div class="sx-ticket-action"><span>${ico("clock",16)} Giờ Việt Nam</span><button type="submit" class="btn primary">${ico("search",18)} Tìm xe</button></div><p class="sx-feedback" role="alert"></p>
  </form></div>`;
}
function quickFilters(){
  return `<div class="sx-quick"><strong>Lọc nhanh</strong><div class="sx-chipset" role="group" aria-label="Lọc nhanh">${["4","5","7","16"].map(x=>chip(seatNames[x],"seats",x)).join("")}${chip("Số tự động","gear","auto")}${chip("Xe điện","fuel","electric")}</div>${filterPanel()}</div>`;
}
function homePage(state){
  return `<div class="sx-page sx-home">${homeSheet(state)}${quickFilters()}
  <section class="sx-explainer"><h2>Đặt xe trong 3 bước</h2><ol>
    <li><span class="sx-stepicon">${ico("search",23)}</span><div><h3>Tìm xe</h3><p>Chọn điểm nhận, thời gian thuê rồi xem giá cho cả chuyến.</p></div></li>
    <li><span class="sx-stepicon">${ico("receipt",23)}</span><div><h3>Đặt xe và chuyển cọc</h3><p>Kiểm tra báo giá và giấy tờ đã duyệt. Tạo đơn để xem thông tin chuyển khoản.</p></div></li>
    <li><span class="sx-stepicon">${ico("car",23)}</span><div><h3>Nhận xe tại chi nhánh</h3><p>Đến địa chỉ trong đơn vào giờ nhận xe đã chọn.</p></div></li>
  </ol></section>
  <section class="sx-money"><h2>Ba khoản tiền khi thuê xe</h2><dl>
    <div><dt>Cọc</dt><dd>Phần tiền thuê trả trước để giữ xe. Khi nhận xe, khoản này được trừ vào tiền thuê. Chỉ hoàn khi huỷ đơn đúng quy định.</dd></div>
    <div><dt>Phần còn lại</dt><dd>Phần tiền thuê sau khi trừ cọc, trả khi nhận xe.</dd></div>
    <div><dt>Thế chấp</dt><dd>Tiền mặt hoặc xe máy kèm cà vẹt để bảo đảm. Hoàn 100% ngay sau khi trả xe.</dd></div>
  </dl></section></div>`;
}
function vehicleCard(car){
  const b=branches[car.branch];
  return `<li class="sx-vehicle"><div class="sx-vehicle-photo" role="img" aria-label="${car.name}, chưa có ảnh">${ico("car",48)}<span>Chưa có ảnh</span></div>
    <div class="sx-vehicle-detail"><h3>${car.name}</h3>${car.unsecured ? '<span class="sx-free">Miễn thế chấp</span>' : ""}<p>${car.seats} chỗ · ${gearNames[car.gear]} · ${fuelNames[car.fuel]}</p>
    <strong>${ico("map-pin",15)} ${b.name}</strong><p>${b.address}</p><p>Cách điểm tìm xe ${String(car.distance).replace(".",",")} km</p></div>
    <div class="sx-vehicle-price"><b>${new Intl.NumberFormat("vi-VN").format(car.price)}đ</b><small>Tiền thuê cả kỳ · chưa gồm bảo hiểm</small>${buttonLink(link("quote","valid",{car:car.id}),"Xem giá "+ico("arrow-right",16),"sx-price-link",`aria-label="Xem giá ${car.name}"`)}</div></li>`;
}
function resultList(state,matches){
  if(state==="loading")return `<div role="status" class="sx-result-status">Đang tìm xe…</div><div aria-hidden="true" class="sx-skeletons"><i></i><i></i><i></i></div>`;
  if(state==="error")return `<section class="sx-blank" role="alert">${ico("alert-circle",26)}<h2>Đã xảy ra lỗi</h2><p>Không kết nối được với máy chủ. Vui lòng thử lại.</p>${buttonLink(link("results","list"),"Thử lại","btn primary")}</section>`;
  if(state==="list"&&!sampled())return `<section class="sx-blank">${ico("calendar",25)}<h2>Chưa có dữ liệu mẫu cho lượt tìm này</h2><p>Bản mẫu có giá cho chuyến nhận tại Quận 1 từ 08:00 ngày 18/12 đến 08:00 ngày 20/12.</p>${buttonLink("results.html?state=list","Xem chuyến mẫu","btn")}</section>`;
  if(state==="empty"||matches.length===0)return `<section class="sx-blank">${ico("search",26)}<h2>Chưa tìm thấy xe phù hợp</h2><p>Bạn có thể đổi vị trí, thời gian hoặc bộ lọc.</p>${buttonLink(link("home",trip.mode),"Sửa tiêu chí tìm xe","btn")}</section>`;
  return `<p class="sx-result-status" role="status">${matches.length} xe phù hợp</p><ul class="sx-vehicle-list">${matches.map(vehicleCard).join("")}</ul>`;
}
function resultsContent(state){
  const matches=state==="list"&&sampled()?matchingCars():[];
  const ids=[...new Set(matches.map(c=>c.branch))];
  return `<section class="sx-r-list" aria-label="Danh sách xe">${resultList(state,matches)}</section>
     <aside class="sx-branch-map"><h2>Bản đồ chi nhánh</h2>${cityMap("results",ids)}
     ${ids.length?`<div class="sx-branch-foot">${ico("map-pin")}<div><strong data-sx-branch>${branches[ids[0]].name}</strong><p data-sx-address>${branches[ids[0]].address}</p></div></div>`:""}</aside>`;
}
function resultsPage(state){
  return `<div class="sx-page sx-results" data-sx-state="${state}"><header class="sx-results-heading"><div><h1>Kết quả tìm xe</h1><p>${ico("map-pin",17)} ${branches[trip.point].area}, TP. Hồ Chí Minh</p></div>${buttonLink(link("home",trip.mode),"Sửa tiêu chí "+ico("chevron-right",16),"btn")}</header>
    <div class="sx-journey"><div><span>Nhận xe</span><b>${dayLabel(trip.start)} · ${trip.from}</b></div><div><span>Trả xe</span><b>${dayLabel(trip.end)} · ${trip.until}</b></div><span class="sx-r-mode">${trip.mode==="hourly"?"Thuê theo giờ":"Thuê theo ngày"}</span></div>
    <div class="sx-results-tools">${filterPanel()}<div class="sx-chipset" aria-label="Lọc nhanh">${chip("Số tự động","gear","auto")}${chip("Xe điện","fuel","electric")}</div><label class="sx-sort">Sắp xếp <select data-sx-sort>${Object.entries(sortNames).map(([k,v])=>`<option value="${k}" ${k===filters.sort?"selected":""}>${v}</option>`).join("")}</select></label></div>
    <div class="sx-r-layout">${resultsContent(state)}</div></div>`;
}
function updateLinks(){
  const page=document.querySelector(".sx-home");
  if(!page)return;
  page.querySelectorAll("a[href]").forEach(a=>{
    const url=new URL(a.href);
    const pageName=url.pathname.split("/").pop().split(".")[0], state=url.searchParams.get("state");
    if(pageName!=="home"||!state)return;
    const extra={};
    if(a.dataset.sxDateLink)extra.pick=a.dataset.sxDateLink;
    if(a.classList.contains("sx-tab")&&state!==trip.mode){
      extra.mode=state;extra.end=state==="hourly"?trip.start:(trip.end===trip.start?defaultEnd:trip.end);extra.until=state==="hourly"?"12:00":"08:00";
    }
    a.href=link("home",state,extra)+url.hash;
  });
}
function keepSearchUrl(){
  const url=new URL(location.href);
  const page=url.pathname.split("/").pop().split(".")[0];
  if(page!=="home"&&page!=="results")return;
  const state=url.searchParams.get("state")||(page==="results"?"list":trip.mode);
  const extra=state==="calendar"?{pick}:{};
  const next=link(page,state,extra)+url.hash;
  try{history.replaceState(null,"",next);}catch{/* Some file viewers only allow navigation via links. */}
}
function sync(){
  document.querySelectorAll("[data-sx-chip]").forEach(el=>{
    const on=filters[el.dataset.sxChip]===el.dataset.value;
    el.setAttribute("aria-pressed",String(on)); const old=el.querySelector("svg");if(old)old.remove();if(on)el.insertAdjacentHTML("beforeend",ico("x",13));
  });
  document.querySelectorAll(".sx-toolbody [name]").forEach(el=>{if(el.type==="checkbox")el.checked=!!filters[el.name];else el.value=filters[el.name]||"";});
  const label=document.querySelector(".sx-tools summary");
  const count=Object.entries(filters).filter(([k,v])=>k!=="sort"&&v!=="").length;
  if(label)label.innerHTML=ico("filter")+" Bộ lọc"+(count?" ("+count+")":"")+" "+ico("chevron-down",15);
  const r=document.querySelector(".sx-results");
  if(r) {
    r.querySelector(".sx-r-layout").innerHTML=resultsContent(r.dataset.sxState);
    r.querySelector(".sx-results-heading a").href=link("home",trip.mode);
  }
  updateLinks();keepSearchUrl();
}
document.addEventListener("click",e=>{
  const el=e.target.closest?.("[data-sx-locate],[data-sx-chip],[data-sx-pin],[data-sx-zoom],[data-sx-accept-pin],[data-sx-month],[data-sx-date],[data-sx-apply]");
  if(!el||!el.closest(".sx-page"))return;
  if(el.hasAttribute("data-sx-locate")){
    trip.point="district";document.querySelector("[data-sx-area]").textContent=branches.district.area+", TP. Hồ Chí Minh";
    document.querySelector("[data-sx-location-status]").textContent="Đã chọn vị trí minh hoạ tại Quận 1.";updateLinks();
  }else if(el.hasAttribute("data-sx-chip")){
    const k=el.dataset.sxChip;filters[k]=filters[k]===el.dataset.value?"":el.dataset.value;sync();
  }else if(el.hasAttribute("data-sx-apply")){
    const wrapper=el.closest(".sx-tools");
    for(const input of wrapper.querySelectorAll("[name]")){
      if(!input.reportValidity())return;
    }
    for(const input of wrapper.querySelectorAll("[name]"))filters[input.name]=input.type==="checkbox"?(input.checked?"yes":""):input.value.trim();
    wrapper.open=false;wrapper.querySelector("summary").focus();sync();
  }else if(el.hasAttribute("data-sx-pin")){
    const map=el.closest(".sx-map");for(const b of map.querySelectorAll("[data-sx-pin]"))b.setAttribute("aria-pressed",String(b===el));
    const id=el.dataset.sxPin;
    if(map.dataset.sxMap==="home"){
      trip.point=id;document.querySelector("[data-sx-area]").textContent=branches[id].area+", TP. Hồ Chí Minh";updateLinks();
    }else{const aside=map.closest("aside");aside.querySelector("[data-sx-branch]").textContent=branches[id].name;aside.querySelector("[data-sx-address]").textContent=branches[id].address;}
  }else if(el.hasAttribute("data-sx-zoom")){el.closest(".sx-map").classList.toggle("sx-zoomed",el.dataset.sxZoom==="in");
  }else if(el.hasAttribute("data-sx-accept-pin")){location.href=link("home",trip.mode)+"#phieu-tim";
  }else if(el.hasAttribute("data-sx-month")){
    displayMonth=new Date(Date.UTC(displayMonth.getUTCFullYear(),displayMonth.getUTCMonth()+Number(el.dataset.sxMonth),1));
    document.querySelector("[data-sx-calendar]").innerHTML=calendarBody();
    document.querySelector(`[data-sx-month="${el.dataset.sxMonth}"]`).focus();
  }else if(el.hasAttribute("data-sx-date")){
    trip[pick]=el.dataset.sxDate;
    if(trip.end<trip.start){if(pick==="start")trip.end=trip.start;else trip.start=trip.end;}
    location.href=link("home",trip.mode)+"#phieu-tim";
  }
});
document.addEventListener("change",e=>{
  const el=e.target;
  if(el.hasAttribute("data-sx-time") && validTime(el.value)){
    trip[el.dataset.sxTime]=el.value;el.previousElementSibling.textContent=el.value;updateLinks();keepSearchUrl();
  }else if(el.hasAttribute("data-sx-sort")){filters.sort=el.value;sync();}
});
document.addEventListener("submit",e=>{
  const form=e.target;if(!form.hasAttribute("data-sx-form"))return;
  e.preventDefault();
  if(trip.end+trip.until<=trip.start+trip.from){form.querySelector(".sx-feedback").textContent="Giờ trả xe phải sau giờ nhận xe.";return;}
  location.href=link("results","list");
});
window.renderSearch=(page,state)=>page==="home"?homePage(state):resultsPage(state);
})();
