(() => {
  "use strict";
  const screens = {
    home: ["Tìm xe", "search", {daily:"Thuê theo ngày",hourly:"Thuê theo giờ",calendar:"Lịch đang mở",map:"Chọn trên bản đồ"}],
    results: ["Kết quả tìm xe", "map", {list:"Có xe",loading:"Đang tìm",empty:"Chưa có xe",error:"Lỗi tìm kiếm"}],
    quote: ["Báo giá", "receipt", {valid:"Còn hạn",expired:"Hết hạn",unavailable:"Xe vừa có người đặt",pending:"Đã có đơn chờ trả cọc",identity:"CCCD chưa được xác minh",license:"GPLX chưa được xác minh",missing:"Thiếu thông tin xe, chi nhánh"}],
    bookings: ["Đơn của tôi", "layers", {list:"Có đơn",empty:"Chưa có đơn"}],
    booking: ["Chi tiết đơn thuê", "car", {pending:"Chờ trả cọc",declared:"Đã báo chuyển cọc",confirmed:"Đã xác nhận",cancelled:"Đã huỷ",cancel:"Xác nhận huỷ",expired:"Hết giờ giữ chỗ",legacy:"Đơn cũ thiếu thông tin",unknown:"Trạng thái mới"}],
    docs: ["Giấy tờ", "file-text", {none:"Chưa nộp",pending:"Chờ xác minh",verified:"Đã xác minh",rejected:"Bị từ chối",renewal:"Bản mới chờ xác minh"}],
    bank: ["Tài khoản ngân hàng", "bank", {empty:"Chưa có",saved:"Đã có",edit:"Đang sửa"}],
    account: ["Tài khoản của tôi", "user", {profile:"Thông tin tài khoản"}],
    system: ["Đăng nhập và điều hướng", "lock", {login:"Đăng nhập",session:"Kiểm tra phiên",callback:"Hoàn tất đăng nhập",error:"Lỗi phiên",notfound:"Trang 404"}],
    brand: ["Nhận diện AresOto", "shield", {logo:"Logo và favicon"}]
  };
  const page = document.body.dataset.page;
  const details = screens[page];
  const query = new URLSearchParams(location.search);
  const state = details && (Object.hasOwn(details[2], query.get("state")) ? query.get("state") : Object.keys(details[2])[0]);
  const publicPages = ["home","results"];
  const privatePages = ["quote","booking","bookings","bank","account","docs"];
  const guest = query.get("auth") === "guest" || (query.get("auth") !== "member" && !privatePages.includes(page));
  const icon = window.AresIcon;
  const escape = (text) => String(text).replace(/[&<>"']/g, ch => ({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[ch]));
  const defaultNext = "account.html?state=profile";
  function localNext(candidate) {
    if (typeof candidate !== "string" || /[\\\r\n]/.test(candidate) || !/^(?:home|results|quote|booking|bookings|docs|bank|account)\.html(?:[?#].*)?$/.test(candidate)) return defaultNext;
    const url = new URL(candidate, location.href);
    return url.pathname.split("/").pop() + url.search + url.hash;
  }
  const memberHref = href => {
    const url = new URL(localNext(href), location.href);
    url.searchParams.set("auth","member");
    return url.pathname.split("/").pop() + url.search + url.hash;
  };
  const loginHref = next => "system.html?state=login&next=" + encodeURIComponent(localNext(next));
  const next = localNext(query.get("next"));
  const callbackHref = "system.html?state=callback&demo=1&next=" + encodeURIComponent(next);
  window.Ares = {icon, screens, next, nextHref:memberHref(next), callbackHref, page, state};
  const isReview = ["index","mobile","brand"].includes(page);
  function navHref(name) {
    const path = name + ".html?state=" + Object.keys(screens[name][2])[0];
    return guest && privatePages.includes(name) ? loginHref(path) : path + (guest ? "" : "&auth=member");
  }
  function menuLinks() {
    return [["home","Tìm xe"],["bookings","Đơn của tôi"],["docs","Giấy tờ"],["bank","Ngân hàng"]].map(([name,label]) => {
      const active = page === name || name === "home" && ["quote","results"].includes(page) || name === "bookings" && page === "booking";
      return '<a href="' + escape(navHref(name)) + '"' + (active ? ' aria-current="page"' : '') + '>' + label + '</a>';
    }).join("");
  }
  const brand = '<a class="wordmark" href="' + escape(navHref("home")) + '" aria-label="AresOto · Trang tìm xe"><img alt="" src="assets/khien-xe.svg" width="36" height="40"><span>AresOto</span></a>';
  function header() {
    const right = guest ? loginHref(defaultNext) : navHref("account");
    return '<div class="topbar-inner site-width">' + brand + '<nav class="site-nav" aria-label="Điều hướng chính">' + menuLinks() + '</nav><div class="nav-actions"><a class="nav-account" href="' + escape(right) + '">' + icon("user",17) + (guest?"Đăng nhập":"Tài khoản") + '</a><button type="button" class="menu-open" aria-label="Mở menu" aria-haspopup="dialog">' + icon("menu") + '</button></div></div>' +
      '<dialog id="mobile-menu" class="mobile-menu" aria-labelledby="menu-title"><div class="menu-title"><h2 id="menu-title">Menu</h2><form method="dialog"><button class="btn" aria-label="Đóng menu">' + icon("x",18) + '</button></form></div><nav aria-label="Điều hướng trên điện thoại">' + menuLinks() + '</nav></dialog>';
  }
  function reviewUrl(name, variant) { return name + ".html?state=" + variant; }
  function option(name, label, selected) { return '<option value="' + name + '"' + (selected ? " selected" : "") + '>' + label + '</option>'; }
  function footer() {
    const chooser = details ? '<label>Trạng thái mẫu<select id="review-state">' + Object.entries(details[2]).map(([s,label]) => option(s,label,state===s)).join("") + '</select></label>' : "";
    const mobile = details && page !== "brand" ? '<a href="mobile.html?screen=' + page + '&amp;state=' + state + '">' + icon("phone",16) + ' Xem ở 375 px</a>' : "";
    return '<div class="site-width review-tools"><div class="tools-links"><a href="index.html">' + icon("grid",16) + ' Mục lục bản mẫu</a>' + mobile + '</div>' + chooser + '</div>';
  }
  function rewired(anchor) {
    if (!anchor || !anchor.closest("main") || isReview || !anchor.hasAttribute("href")) return;
    const raw = anchor.getAttribute("href");
    if (!/^(?:home|results|quote|booking|bookings|docs|bank|account)\.html(?:[?#]|$)/.test(raw)) return;
    const url = new URL(raw, location.href);
    const dest = url.pathname.split("/").pop().split(".")[0];
    if (publicPages.includes(page) && guest && privatePages.includes(dest)) anchor.setAttribute("href",loginHref(raw));
    else if (!guest && publicPages.includes(dest) && !url.searchParams.has("auth")) anchor.setAttribute("href",memberHref(raw));
  }
  function render() {
    document.querySelector(".topbar").innerHTML = header();
    const main = document.getElementById("content");
    if (publicPages.includes(page)) main.innerHTML = window.renderSearch(page,state);
    else if (["quote","booking","bookings"].includes(page)) main.innerHTML = window.renderBooking(page,state);
    else if (isReview) main.innerHTML = window.renderReview(page, state);
    else main.innerHTML = window.renderProfile(page,state);
    if (details) document.title = details[0] + " · " + details[2][state] + " | AresOto";
    document.querySelector("#review-footer").innerHTML = footer();
    main.querySelectorAll("a[href]").forEach(rewired);
    document.addEventListener("click", e => rewired(e.target.closest("a[href]")), true);
    new MutationObserver(records => records.forEach(record => record.addedNodes.forEach(node => {
      if (node.nodeType !== Node.ELEMENT_NODE) return;
      if (node.matches("a[href]")) rewired(node);
      node.querySelectorAll("a[href]").forEach(rewired);
    }))).observe(main,{childList:true,subtree:true});
    const drawer = document.querySelector("#mobile-menu");
    const opener = document.querySelector(".menu-open");
    opener.addEventListener("click", () => drawer.showModal());
    drawer.addEventListener("close", () => opener.focus());
    document.getElementById("review-state")?.addEventListener("change", e => {
      const url = new URL(location.href);
      url.searchParams.set("state", e.target.value);
      location.href = url.href;
    });
    if (window.self !== window.top) {
      document.body.classList.add("framed");
      document.getElementById("review-footer").hidden = true;
    }
    document.dispatchEvent(new CustomEvent("ares:ready",{detail:{page,state}}));
  }
  document.addEventListener("DOMContentLoaded",render,{once:true});
})();
