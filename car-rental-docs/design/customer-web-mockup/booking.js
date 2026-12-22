(() => {
  "use strict";

  const centralRental = {
    vehicle: "Toyota Vios",
    vehicleCode: "XE-8KQ4M2",
    branch: "Chi nhánh Quận 1",
    branchCode: "CN-3TR7WK",
    address: "12 Nguyễn Huệ, Quận 1, TP. Hồ Chí Minh",
    start: "T6 18/12 · 08:00",
    end: "CN 20/12 · 08:00",
    lines: [
      { dayType: "WEEKDAY", start: "T6 18/12 · 08:00", amount: 850000, uplift: 0 },
      { dayType: "WEEKEND", start: "T7 19/12 · 08:00", amount: 1020000, uplift: 0.2 },
    ],
    rentalAmount: 1870000,
    insuranceFee: 120000,
    totalAmount: 1990000,
    deposit: 597000,
    balance: 1393000,
  };

  // Mỗi bộ mẫu mang các dòng và số tiền đã có trên response.
  const quoteFixtures = {
    vios: { ...centralRental, code: "DT-2612-7QW3ZR" },
    vf5: {
      ...centralRental,
      code: "DT-2612-P4KS8N",
      vehicle: "VinFast VF 5",
      vehicleCode: "XE-A2KM93",
      lines: [
        { dayType: "WEEKDAY", start: centralRental.start, amount: 750000, uplift: 0 },
        { dayType: "WEEKEND", start: "T7 19/12 · 08:00", amount: 900000, uplift: 0.2 },
      ],
      rentalAmount: 1650000, totalAmount: 1770000, deposit: 531000, balance: 1239000,
    },
    accent: {
      ...centralRental,
      code: "DT-2612-V3NT6Z",
      vehicle: "Hyundai Accent",
      vehicleCode: "XE-4Z6P8K",
      branch: "Chi nhánh Bình Thạnh",
      branchCode: "CN-B9Q3TK",
      address: "35 Xô Viết Nghệ Tĩnh, Bình Thạnh, TP. Hồ Chí Minh",
      lines: [
        { dayType: "WEEKDAY", start: centralRental.start, amount: 700000, uplift: 0 },
        { dayType: "WEEKEND", start: "T7 19/12 · 08:00", amount: 840000, uplift: 0.2 },
      ],
      rentalAmount: 1540000, totalAmount: 1660000, deposit: 498000, balance: 1162000,
    },
  };
  const dayLabels = { WEEKDAY: "Ngày thường", WEEKEND: "Cuối tuần", HOLIDAY: "Ngày lễ" };
  const params = new URLSearchParams(window.location.search);
  const selectedCar = Object.hasOwn(quoteFixtures, params.get("car")) ? params.get("car") : null;
  const selectedRental = quoteFixtures[selectedCar ?? "vios"];
  const carQuery = selectedCar ? "&car=" + selectedCar : "";

  const rentalSamples = {
    pending: selectedRental,
    confirmed: {
      ...centralRental,
      code: "DT-2612-4Z6P8K",
      vehicle: "Hyundai Accent",
      vehicleCode: "XE-4Z6P8K",
      start: "T6 25/12 · 08:00",
      end: "CN 27/12 · 08:00",
      lines: [
        { dayType: "WEEKDAY", start: "T6 25/12 · 08:00", amount: 800000, uplift: 0 },
        { dayType: "WEEKEND", start: "T7 26/12 · 08:00", amount: 960000, uplift: 0.2 },
      ],
      rentalAmount: 1760000,
      totalAmount: 1880000,
      deposit: 564000,
      balance: 1316000,
    },
    cancelled: {
      ...centralRental,
      code: "DT-2612-H83K2N",
      vehicle: "Kia Sonet",
      vehicleCode: "XE-H83K2N",
      start: "T2 14/12 · 08:00",
      end: "T4 16/12 · 08:00",
      lines: [
        { dayType: "WEEKDAY", start: "T2 14/12 · 08:00", amount: 760000, uplift: 0 },
        { dayType: "WEEKDAY", start: "T3 15/12 · 08:00", amount: 760000, uplift: 0 },
      ],
      rentalAmount: 1520000,
      totalAmount: 1640000,
      deposit: 492000,
      balance: 1148000,
    },
  };

  const statuses = {
    pending: ["Chờ trả cọc", "warn"],
    confirmed: ["Đã xác nhận", "ok"],
    cancelled: ["Đã huỷ", "neutral"],
    unknown: ["Chưa rõ trạng thái", "neutral"],
  };

  const quoteErrors = {
    expired: ["Báo giá đã hết hạn. Hãy yêu cầu báo giá mới.", "warn"],
    unavailable: ["Xe vừa được giữ hoặc đặt trong khung giờ này. Hãy chọn xe khác hoặc đổi giờ thuê.", "danger"],
    pending: ["Bạn đã có một đơn đang chờ trả cọc.", "warn"],
    identity: ["Bạn cần nộp căn cước và được xác minh trước khi đặt xe.", "warn"],
    license: ["Bạn cần nộp giấy phép lái xe và được xác minh trước khi đặt xe.", "warn"],
  };

  const formatAmount = new Intl.NumberFormat("vi-VN");
  const formatUplift = new Intl.NumberFormat("vi-VN", {
    style: "percent",
    maximumFractionDigits: 2,
    signDisplay: "exceptZero",
  });
  const icon = (name, size) => window.Ares.icon(name, size);
  const money = (amount) => `${formatAmount.format(amount)}đ`;
  const searchKeys = ["mode", "point", "start", "end", "from", "until", "seats", "gear", "fuel", "make", "model", "sort", "radius", "min", "max", "unsecured"];
  const originalSearch = new URLSearchParams();
  for (const key of searchKeys) {
    if (params.has(key)) originalSearch.set(key, params.get(key));
  }
  const searchQuery = originalSearch.size ? "&" + originalSearch : "";
  const resultHref = "results.html?state=list&auth=member" + searchQuery;

  function bookingHref(state, sample, keepCar = true) {
    return `booking.html?state=${state}${sample ? `&sample=${sample}` : ""}${keepCar ? carQuery + searchQuery : ""}`;
  }

  const currentQuote = { vios: "BG-2612-7QW3ZR", vf5: "BG-2612-P4KS8N", accent: "BG-2612-V3NT6Z" }[selectedCar || "vios"];

  function action(url, label, primary = false, next = false) {
    return `<a href="${url}" class="btn${primary ? " primary" : ""}">${label}${next ? icon("arrow-right", 17) : ""}</a>`;
  }

  function statusPill(state) {
    const [label,tone] = statuses[state] || statuses.pending;
    return `<span class="bk-pill bk-${tone}"><span aria-hidden="true"></span>${label}</span>`;
  }

  function alertStrip(text, tone = "warn", role = "alert") {
    return `<div class="bk-notice bk-${tone}" role="${role}">${icon(tone === "ok" ? "check" : "alert-circle", 18)}<p>${text}</p></div>`;
  }

  function backLink(url, label) {
    return `<a class="bk-back" href="${url}">${icon("arrow-left", 16)}${label}</a>`;
  }

  function illustration(rental, compact = false) {
    return `<div class="bk-car-art${compact ? " bk-car-art-small" : ""}" role="img" aria-label="${rental.vehicle} · chưa có ảnh">
      <svg aria-hidden="true" viewBox="0 0 300 120" fill="none" stroke="currentColor" stroke-width="2.25" stroke-linecap="round" stroke-linejoin="round">
        <path opacity=".25" d="M16 100h268M34 105h64m95 0h45"/>
        <path d="m23 81 4-14c2-6 8-8 22-11l28-5 35-25c5-4 12-6 20-6h29c12 0 21 4 32 11l28 19 34 8c10 2 17 6 20 13l3 10-1 8-11 4h-13c0-12-7-22-20-22s-21 10-21 22H92c0-12-7-22-20-22S51 81 51 93H34l-12-4z"/>
        <path d="m89 50 26-20c4-3 9-5 16-5h9l-3 25zm56-25h15c9 0 18 3 27 10l18 14h-61zM101 58l-1 19 5 9h41m15-29h9m-59 0h8m82 0 5 9m53-1 12 4-1 4-13-3M29 67l13-3-2 6-12 2"/>
        <circle cx="72" cy="92" r="13"/><circle cx="233" cy="92" r="13"/><circle cx="72" cy="92" r="6" opacity=".6"/><circle cx="233" cy="92" r="6" opacity=".6"/>
      </svg>${compact ? "" : '<span>Chưa có ảnh xe</span>'}
    </div>`;
  }

  function timeCell(label, formatted) {
    const [date, time] = formatted.split(" · ");
    return `<div class="bk-time-cell"><dt>${label}</dt><dd><strong>${time}</strong><span>${date}</span></dd></div>`;
  }

  function timeTicket(rental) {
    return `<div class="bk-ticket-shadow"><p class="bk-zone">Lịch thuê · giờ Việt Nam</p><dl class="bk-time-band" aria-label="Lịch thuê theo giờ Việt Nam">
      ${timeCell("Nhận xe", rental.start)}${timeCell("Trả xe", rental.end)}
    </dl></div>`;
  }

  function branchBlock(rental, missing = false) {
    return `<div class="bk-branch">${icon("map-pin", 19)}<div><p class="bk-label">Chi nhánh nhận xe</p>
      <strong>${missing ? rental.branchCode : rental.branch}</strong><p>${missing ? "Không còn tra được thông tin chi nhánh." : rental.address}</p></div></div>`;
  }

  function vehicleCard(rental, missing = false) {
    return `<article class="bk-box bk-trip" aria-labelledby="bk-vehicle"><div class="bk-trip-overview">
      <span class="bk-trip-icon">${icon("car", 32)}</span><div><p class="bk-label">Xe thuê</p><h2 id="bk-vehicle">${missing ? rental.vehicleCode : rental.vehicle}</h2>
      <p class="bk-ref">${missing ? "Không còn tra được thông tin xe." : rental.vehicleCode}</p></div></div>
      ${timeTicket(rental)}${branchBlock(rental,missing)}</article>`;
  }

  function priceRow(label, value, type = "") {
    return `<div class="bk-price-line ${type}"><dt>${label}</dt><dd>${money(value)}</dd></div>`;
  }

  function receipt(rental, booking = false) {
    const lines = rental.lines.map(line => {
      const uplift = line.dayType && Number.isFinite(line.uplift) && line.uplift > 0
        ? `<span class="bk-uplift">${formatUplift.format(line.uplift)}</span>` : "";
      return `<div class="bk-price-line bk-item"><dt>Tiền thuê theo ngày
        <span class="bk-item-meta">${line.start} · ${dayLabels[line.dayType] || "Tiền thuê"} ${uplift}</span>
      </dt><dd>${money(line.amount)}</dd></div>`;
    }).join("");
    return `<dl class="bk-prices">${lines}${priceRow("Tiền thuê",rental.rentalAmount,"bk-subtotal")}
      ${priceRow("Phí bảo hiểm",rental.insuranceFee)}${priceRow("Tổng cộng",rental.totalAmount,"bk-total")}</dl>
      ${booking ? `<dl class="bk-pay-split">${priceRow("Cọc", rental.deposit)}${priceRow("Phần còn lại", rental.balance)}</dl>` : ""}`;
  }

  function quoteAction(state) {
    if(state === "expired") return action("quote.html?state=valid" + carQuery + searchQuery, "Tạo báo giá mới", true, true);
    if(state === "unavailable") return action(resultHref, "Tìm xe khác cùng khung giờ", true, true);
    if(state === "pending") return action(bookingHref("pending"), "Mở đơn đang chờ trả cọc", true, true);
    if(state === "identity" || state === "license") return action("docs.html?state=none", "Về Giấy tờ", true, true);
    return action(bookingHref("pending"), "Đặt xe", true, true);
  }

  function quotePage(state) {
    const error = quoteErrors[state];
    return `<div class="bk-page">${backLink(resultHref, "Về trang tìm xe")}
      <header class="bk-page-head"><div><h1>Báo giá</h1><p class="bk-ref">${currentQuote}</p></div>
      ${state === "valid" ? '<span class="bk-pill bk-ok"><span></span>Còn hiệu lực</span>' : ""}</header>
      <div class="bk-layout">${vehicleCard(selectedRental, state === "missing")}
      <section class="bk-box bk-receipt" aria-labelledby="bk-prices"><h2 id="bk-prices">Chi tiết giá</h2>
        ${receipt(selectedRental)}<p class="bk-caption">Số tiền cọc hiện sau khi tạo đơn.</p>
        ${error ? alertStrip(...error) : ""}
        <div class="bk-actions">${quoteAction(state)}</div></section></div>
    </div>`;
  }

  function countdownText(seconds) {
    return [Math.floor(seconds/3600), Math.floor(seconds/60)%60,seconds%60].map(n => String(n).padStart(2,"0")).join(":");
  }

  function holdStrip(state) {
    if(state === "legacy") return `<section class="bk-hold bk-hold-legacy"><div>${icon("clock",22)}<h2>Thời gian giữ chỗ còn lại</h2></div><p>Chưa có thông tin về hạn giữ chỗ.</p></section>`;
    // Đồng hồ mẫu chạy từ thời điểm nhận response và giữ mốc đó khi tải lại trang.
    const sampledAt = Date.parse("2026-12-17T10:15:08+07:00");
    const holdExpiresAt = state === "declared" ? "2026-12-17T22:15:08+07:00" : "2026-12-17T10:30:00+07:00";
    const end = Date.parse(holdExpiresAt);
    let previewStarted = Number(history.state?.bkClock?.[state]);
    if (!Number.isFinite(previewStarted)) {
      previewStarted = Date.now();
      history.replaceState({ ...history.state, bkClock: { ...history.state?.bkClock, [state]: previewStarted } }, "");
    }
    const deadline = previewStarted + (end - sampledAt);
    const seconds = state === "expired" ? 0 : Math.max(0, Math.ceil((deadline - Date.now()) / 1000));
    const cutoff = state === "declared" ? "22:15" : "10:30";
    return `<section class="bk-hold" aria-labelledby="bk-hold-heading"><div><span class="bk-clock-icon">${icon("clock",23)}</span><div>
      <h2 id="bk-hold-heading">Thời gian giữ chỗ còn lại</h2><p>Hạn giữ chỗ lúc T5 17/12 · ${cutoff} (giờ Việt Nam)</p></div></div>
      <span class="bk-time-digits" role="timer" aria-labelledby="bk-hold-heading" data-bk-deadline="${state === "expired" ? 0 : deadline}">${countdownText(seconds)}</span></section>`;
  }

  function transferField(label, text, copy) {
    return `<div><dt>${label}</dt><dd>${text}</dd>${copy === undefined ? "" : `<button class="bk-copy" type="button" data-bk-copy="${copy}" aria-label="Sao chép ${label.toLowerCase()}">${icon("copy",17)}</button>`}</div>`;
  }

  function cancelTrigger() {
    return '<button class="btn bk-cancel" type="button" data-bk-cancel>Huỷ đơn</button>';
  }

  function transfer(rental,state) {
    if(state === "expired" || state === "legacy") {
      const expired = state === "expired";
      const message = expired ? "Hạn giữ chỗ đã qua. Vui lòng chờ trạng thái đơn được cập nhật." : "Đơn này chưa có thông tin chuyển khoản cọc.";
      return `<section class="bk-box bk-transfer">${alertStrip(message,"warn","status")}<div class="bk-actions">${expired ? action(bookingHref("cancelled","pending"),"Cập nhật trạng thái",true) : ""}${cancelTrigger()}</div></section>`;
    }
    const declared = state === "declared";
    return `<section class="bk-box bk-transfer" aria-labelledby="bk-transfer-heading">
      <h2 id="bk-transfer-heading">Thông tin chuyển khoản cọc</h2>
      ${declared ? alertStrip("Đã báo chuyển cọc. Đang chờ kế toán đối chiếu.","ok","status") : ""}
      <p class="bk-caption">Môi trường thử nghiệm. Không chuyển tiền thật.</p>
      <dl class="bk-account">${transferField("Ngân hàng","DEMO")}${transferField("Chủ tài khoản","ARESOTO DEMO")}
        ${transferField("Số tài khoản","0000123456","0000123456")}${transferField("Số tiền cọc",money(rental.deposit),String(rental.deposit))}
        ${transferField("Nội dung chuyển khoản",rental.code,rental.code)}</dl>
      <p class="bk-copy-feedback" role="status" data-bk-feedback></p>
      <div class="bk-actions">${declared ? "" : action(bookingHref("declared"),"Tôi đã chuyển khoản",true,true)}${cancelTrigger()}</div></section>`;
  }

  function cancelDialog(rental) {
    return `<dialog class="bk-modal" aria-labelledby="bk-modal-title" aria-describedby="bk-modal-message">
      <h2 id="bk-modal-title">Huỷ đơn ${rental.code}?</h2><p id="bk-modal-message">Chỗ giữ xe của đơn sẽ được giải phóng.</p>
      <div class="bk-actions"><form method="dialog"><button class="btn" type="submit" autofocus>Giữ đơn</button></form>
      ${action(bookingHref("cancelled","pending"), "Xác nhận huỷ đơn", true)}</div></dialog>`;
  }

  function bookingPage(state) {
    const onHold = ["pending","cancel","declared","expired","legacy"].includes(state);
    const sample = selectedCar || params.get("sample") === "pending" ? "pending" : state === "confirmed" || state === "cancelled" ? state : "pending";
    const rental = rentalSamples[sample];
    const listURL = "bookings.html?state=list" + carQuery + searchQuery + (sample === "pending" ? "&latest=" + state : "");
    return `<div class="bk-page">${backLink(listURL,"Về Đơn của tôi")}
      <header class="bk-page-head"><div><h1>Chi tiết đơn thuê</h1><p class="bk-ref">${rental.code}</p></div>${statusPill(state)}</header>
      ${onHold ? holdStrip(state) : ""}
      <div class="bk-layout"><div class="bk-stack">${vehicleCard(rental)}${onHold ? transfer(rental,state) : ""}</div>
      <section class="bk-box bk-receipt" aria-labelledby="bk-prices"><h2 id="bk-prices">Chi tiết giá</h2>${receipt(rental,true)}</section></div>
      ${onHold ? cancelDialog(rental) : ""}</div>`;
  }

  function bookingListCard(state,rental,isCurrent = false) {
    const detailURL = bookingHref(state,isCurrent ? "pending" : "",isCurrent);
    return `<li class="bk-box bk-list-card"><div class="bk-history-overview">${illustration(rental,true)}
      <div><p class="bk-ref">${rental.code}</p><h2>${rental.vehicle}</h2></div>${statusPill(state)}</div>
      <div class="bk-history-body">${timeTicket(rental)}${branchBlock(rental)}</div>
      <div class="bk-history-footer"><p>Tổng cộng <strong>${money(rental.totalAmount)}</strong></p>
      <a href="${detailURL}" class="btn" aria-label="Xem đơn ${rental.code}">Xem đơn${icon("arrow-right",16)}</a></div></li>`;
  }

  function bookingsPage(state) {
    if(state === "empty") return `<div class="bk-page"><h1>Đơn của tôi</h1><div class="bk-box bk-empty">${icon("receipt",42)}
      <p>Bạn chưa có đơn thuê.</p>${action("home.html?state=daily&auth=member","Tìm xe",true,true)}</div></div>`;
    const latest = ["confirmed","cancelled","unknown","declared"].includes(params.get("latest")) ? params.get("latest") : "pending";
    return `<div class="bk-page"><h1>Đơn của tôi</h1><ul class="bk-history">
      ${bookingListCard(latest,selectedRental,true)}${bookingListCard("confirmed",rentalSamples.confirmed)}</ul>
      <div class="bk-more"><button type="button" class="btn" data-bk-more>Xem thêm đơn</button><p role="status" data-bk-more-feedback></p></div></div>`;
  }

  let countdown;
  document.addEventListener("ares:ready",({detail}) => {
    if(detail?.page !== "booking") return;
    const dialog = document.querySelector(".bk-modal");
    const trigger = document.querySelector("[data-bk-cancel]");
    if(dialog) {
      dialog.addEventListener("close",() => trigger?.focus());
      if(detail.state === "cancel") { trigger?.focus(); dialog.showModal(); }
    }
    window.clearInterval(countdown);
    const timer = document.querySelector("[data-bk-deadline]");
    const deadline = Number(timer?.dataset.bkDeadline);
    if (!(deadline > 0)) return;
    countdown = window.setInterval(() => {
      const left = Math.max(0, Math.ceil((deadline-Date.now())/1000));
      timer.textContent = countdownText(left);
      if(left === 0) { window.clearInterval(countdown); location.replace(bookingHref("expired")); }
    },1000);
  });

  document.addEventListener("click",async event => {
    const target = event.target;
    if(!(target instanceof Element)) return;
    if(target.closest("[data-bk-cancel]")) {
      document.querySelector(".bk-modal")?.showModal();
      return;
    }
    const more = target.closest("[data-bk-more]");
    if(more) {
      const list = document.querySelector(".bk-history");
      list.insertAdjacentHTML("beforeend",bookingListCard("cancelled",rentalSamples.cancelled));
      list.lastElementChild.querySelector("a").focus();
      more.remove();
      document.querySelector("[data-bk-more-feedback]").textContent = "Đã tải thêm một đơn.";
      return;
    }
    const copy = target.closest("[data-bk-copy]");
    if(!copy) return;
    const feedback = document.querySelector("[data-bk-feedback]");
    try {
      await navigator.clipboard.writeText(copy.dataset.bkCopy);
      feedback.textContent = "Đã sao chép " + copy.getAttribute("aria-label").slice("Sao chép ".length) + ".";
    } catch { feedback.textContent = "Không sao chép được. Bạn có thể sao chép thủ công."; }
  });

  window.renderBooking = (page,state) => page === "quote" ? quotePage(state) : page === "bookings" ? bookingsPage(state) : bookingPage(state);
})();
