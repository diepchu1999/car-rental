(() => {
  "use strict";
  const glyphs = {
    "arrow-right":"M4 12h15m-6-6 6 6-6 6", "arrow-left":"M20 12H5m6-6-6 6 6 6",
    "arrow-up-right":"M6 18 18 6M7 6h11v11", "chevron-right":"m9 5 7 7-7 7", "chevron-left":"m15 5-7 7 7 7",
    "chevron-down":"m5 9 7 7 7-7", menu:"M3 5h18M3 12h18M3 19h18", x:"m6 6 12 12M18 6 6 18",
    check:"m4 12 5 5L20 6", plus:"M12 5v14M5 12h14",minus:"M5 12h14",
    calendar:"M5 5h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2zm2-3v6m10-6v6M3 11h18",
    "map-pin":"M20 10c0 6-8 12-8 12S4 16 4 10a8 8 0 1 1 16 0zm-5 0a3 3 0 1 1-6 0 3 3 0 0 1 6 0",
    navigation:"m21 3-7 18-3-8-8-3z", map:"m2 6 6-3 8 3 6-3v15l-6 3-8-3-6 3zm6-3v15m8-12v15",
    clock:"M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0zm-9-5v5l3 2",
    search:"M17 10a7 7 0 1 1-14 0 7 7 0 0 1 14 0zm-2 5 6 6",
    filter:"M3 6h6m5 0h7M3 12h12m5 0h1M3 18h2m5 0h11M9 4v4m6 2v4M6 16v4",
    car:"M3 13 5 8l1-2h12l3 7v6h-3v-2H6v2H3zm1-1h16M6 14h2m8 0h2",
    shield:"m12 2 8 3v6c0 5-3 8-8 11-5-3-8-6-8-11V5z",
    copy:"M8 8h12v13H8zm8-3V3H4v13h1",
    "alert-circle":"M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0zm-9-5v6m0 3v.01",
    receipt:"M5 3l2 1.5L9.5 3l2.5 1.5L14.5 3 17 4.5 19 3v18l-2-1.5-2.5 1.5-2.5-1.5L9.5 21 7 19.5 5 21zm4 5h6m-6 4h6m-6 4h4",
    bank:"m2 9 10-6 10 6zM5 12v6m5-6v6m4-6v6m5-6v6M3 21h18",
    "file-text":"M6 2h8l4 4v16H6zm7 0v5h5M9 12h6m-6 4h6",
    user:"M16 8a4 4 0 1 1-8 0 4 4 0 0 1 8 0zM4 21v-2c0-3 4-5 8-5s8 2 8 5v2",
    refresh:"M20 10a8 8 0 0 0-14-4L3 9m0-6v6h6m-5 5a8 8 0 0 0 14 4l3-3m0 6v-6h-6",
    upload:"M12 16V3m-5 5 5-5 5 5M3 16v5h18v-5", lock:"M6 10h12v11H6zm2 0V7a4 4 0 0 1 8 0v3",
    phone:"M7 2h10v20H7zm3 17h4", grid:"M3 3h7v7H3zm11 0h7v7h-7zM3 14h7v7H3zm11 0h7v7h-7z",
    image:"M3 4h18v16H3zm0 13 5-5 4 4 4-6 5 7M8 8h.01",
    compass:"M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0zm-6-3-2 4-4 2 2-4z",
    "log-in":"M14 3h6v18h-6M3 12h12m-5-5 5 5-5 5", layers:"m2 8 10-6 10 6-10 6zm1 4 9 5 9-5m-18 5 9 5 9-5"
  };
  function icon(name, size = 20) {
    const path = glyphs[name] || glyphs["file-text"];
    return '<svg class="icon" aria-hidden="true" focusable="false" width="' + size + '" height="' + size + '" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="' + path + '"/></svg>';
  }
  window.AresIcon = icon;
})();
