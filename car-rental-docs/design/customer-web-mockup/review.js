(() => {
  "use strict";
  const {screens,icon} = window.Ares;
  const params = new URLSearchParams(location.search);
  const options = (values,chosen) => Object.entries(values).map(([key,label]) =>
    '<option value="' + key + '"' + (key === chosen ? ' selected' : '') + '>' + label + '</option>').join("");
  const pageLabels = Object.fromEntries(Object.entries(screens).filter(([key]) => key!=="brand").map(([key,value]) => [key,value[0]]));
  function catalog() {
    const groups = [
      ["Tìm và đặt xe",["home","results","quote"]],
      ["Quản lý chuyến đi",["bookings","booking"]],
      ["Hồ sơ khách thuê",["docs","bank","account"]],
      ["Phiên đăng nhập và nhận diện",["system","brand"]]
    ];
    function screenRow(page) {
      const [title,glyph,states] = screens[page];
      const first = Object.keys(states)[0];
      return '<article class="rv-row"><h3><a href="' + page + '.html?state=' + first + '">' + icon(glyph,21) + title + '</a></h3><div class="rv-variants">' +
        Object.entries(states).map(([key,label]) => '<a href="' + page + '.html?state=' + key + '">' + label + '</a>').join("") + '</div></article>';
    }
    return '<div class="rv-page"><header class="rv-head"><h1>Duyệt giao diện khách thuê</h1><p>Chọn một trạng thái để mở thẳng màn hình, hoặc bắt đầu từ trang tìm xe để thử một chuyến mẫu.</p><div class="row"><a class="btn primary" href="home.html">Mở trang tìm xe ' + icon("arrow-right",17) + '</a><a class="btn" href="mobile.html">' + icon("phone",17) + ' Xem trên điện thoại</a></div></header>' +
      groups.map(([title,pages]) => '<section class="rv-group"><h2>' + title + '</h2><div>' + pages.map(screenRow).join("") + '</div></section>').join("") + '</div>';
  }
  function phone() {
    const page = Object.hasOwn(pageLabels,params.get("screen")) ? params.get("screen") : "home";
    const states = screens[page][2];
    const state = Object.hasOwn(states,params.get("state")) ? params.get("state") : Object.keys(states)[0];
    const href = page + ".html?state=" + state;
    return '<div class="rv-phone"><section class="rv-phone-controls"><h1>Bản điện thoại</h1><p>Khung xem rộng 375 px. Bạn có thể thao tác trực tiếp trong khung.</p><label>Màn hình<select id="rv-screen">' + options(pageLabels,page) +
      '</select></label><label>Trạng thái<select id="rv-state">' + options(states,state) + '</select></label><a class="btn" id="rv-full" href="' + href + '">Mở toàn màn hình ' + icon("arrow-up-right",16) + '</a></section><div class="rv-frame"><iframe src="' + href + '" title="Bản điện thoại · ' + pageLabels[page] + '"></iframe></div></div>';
  }
  function identity() {
    return '<div class="rv-page"><header class="rv-head"><h1>Nhận diện AresOto</h1></header><section class="rv-brand" aria-label="Logo và biểu tượng"><div class="rv-brand-main"><img src="assets/khien-xe.svg" alt=""><strong>AresOto</strong></div><div class="rv-brand-compact"><h2>Biểu tượng</h2><div><img src="assets/khien-xe.svg" width="48" alt="Khiên xe 48 px"><img src="assets/favicon.svg" width="32" alt="Biểu tượng 32 px"><img src="assets/favicon.svg" width="16" alt="Favicon 16 px"></div></div></section><section class="rv-colors"><h2>Màu và kiểu chữ</h2><div><span class="rv-petrol"></span><p>Petrol <b>#075968</b></p></div><div><span class="rv-ivory"></span><p>Trắng ngà <b>#F7F4EE</b></p></div><div><p class="rv-typespec">Barlow Semi Condensed</p><p>Work Sans cho nội dung và biểu mẫu.</p></div></section></div>';
  }
  window.renderReview = (page) => page === "index" ? catalog() : page === "mobile" ? phone() : identity();
  document.addEventListener("ares:ready", ({detail}) => {
    if (detail.page !== "mobile") return;
    const page = document.getElementById("rv-screen");
    const state = document.getElementById("rv-state");
    const frame = document.querySelector(".rv-frame iframe");
    function change(newPage) {
      if (newPage) state.innerHTML = options(screens[page.value][2]);
      const dest = page.value + ".html?state=" + state.value;
      frame.src = dest;
      frame.title = "Bản điện thoại · " + pageLabels[page.value];
      document.getElementById("rv-full").href = dest;
    }
    page.addEventListener("change", () => change(true));
    state.addEventListener("change", () => change(false));
  });
})();
