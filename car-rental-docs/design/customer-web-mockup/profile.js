(() => {
  "use strict";

  const documents = {
    identity: { title: "Căn cước công dân", short: "CCCD", icon: "file-text", code: "GT-ID0001" },
    license: { title: "Giấy phép lái xe", short: "GPLX", icon: "car", code: "GT-DL0001" },
  };
  const statuses = {
    pending: ["Chờ xác minh", "warn", "clock"],
    verified: ["Đã xác minh", "ok", "check"],
    rejected: ["Bị từ chối", "pf-bad", "alert-circle"],
  };
  // Câu hướng dẫn của rejection-guidance.ts (BR-130), cùng thứ tự với bộ chọn duyệt.
  const reasons = {
    ILLEGIBLE: ["Ảnh khó đọc", "Ảnh bị mờ, loá hoặc bị che. Hãy chụp lại ở nơi đủ sáng, giữ máy thẳng để thấy rõ mọi chữ."],
    MISSING_SIDE: ["Thiếu mặt giấy tờ", "Còn thiếu ảnh một mặt. Hãy tải đủ cả mặt trước và mặt sau."],
    DATA_MISMATCH: ["Sai thông tin", "Thông tin bạn nhập chưa khớp với ảnh. Hãy kiểm tra lại số giấy tờ, họ tên và các ngày theo đúng ảnh."],
    EXPIRED: ["Giấy tờ hết hạn", "Giấy tờ đã hết hạn. Hãy nộp giấy tờ còn hạn."],
    HOLDER_MISMATCH: ["Khác chủ giấy tờ", "CCCD và giấy phép lái xe không cùng một người. Người thuê phải là người lái xe, hãy nộp giấy tờ của chính bạn."],
    SUSPECTED_FORGERY: ["Cần ảnh bản gốc", "Chưa xác minh được giấy tờ này. Hãy chụp trực tiếp bản gốc, không chụp lại bản photo hay ảnh trên màn hình."],
  };
  const bankLabels = {
    bankCode: "Mã ngân hàng",
    accountNumber: "Số tài khoản",
    accountHolder: "Chủ tài khoản",
  };
  const bankFixture = { bankCode: "DEMO", accountNumber: "000000001234", accountHolder: "KHACH THUE MAU" };
  const savedAccounts = new WeakMap();
  const previews = new WeakMap();
  let demoSubmission = 0;
  const icon = (name, size = 20) => window.Ares.icon(name, size);
  const link = (href, label, style = "") => '<a class="btn ' + style + '" href="' +
    String(href).replaceAll("&", "&amp;").replaceAll('"', "&quot;").replaceAll("<", "&lt;") + '">' + label + '</a>';
  const button = (action, label, style = "") => '<button type="button" class="btn ' + style + '" data-pf-action="' + action + '">' + label + '</button>';
  const iconPlate = name => '<span class="pf-icon-plate" aria-hidden="true">' + icon(name, 28) + '</span>';

  function keyedList(entries, style = "") {
    return '<dl class="pf-fields ' + style + '">' + entries.map(([key, value]) =>
      '<div><dt>' + key + '</dt><dd>' + value + '</dd></div>'
    ).join("") + '</dl>';
  }

  function documentMeta(type, version = "new") {
    const old = version === "old";
    const fields = [
      ["Mã hồ sơ", old ? "GT-OLD001" : documents[type].code],
      ["Ngày nộp", old ? "03/02/2025" : "10/12/2026"],
    ];
    if (type === "license") fields.push(["Ngày cấp", old ? "Chưa có" : "12/05/2026"]);
    fields.push(["Ngày hết hạn", old ? "20/12/2026" : "12/05/2036"]);
    return keyedList(fields);
  }

  function rejection(stateReason, type) {
    const reasonOptions = Object.entries(reasons).map(([code, [title]]) =>
      '<option value="' + code + '"' + (stateReason === code ? " selected" : "") + '>' + title + '</option>'
    ).join("");
    return '<div class="pf-rejection"><div>' + icon("alert-circle") +
      '<p data-guidance aria-live="polite">' + reasons[stateReason][1] + '</p></div>' +
      '<label class="pf-reason" for="reason-' + type + '">Mẫu lý do từ chối' +
      '<select id="reason-' + type + '" data-pf-reason>' + reasonOptions + '</select></label></div>';
  }

  function documentBody(type, view) {
    if (view === "none") return '<p class="pf-empty-line">Bạn chưa nộp giấy tờ này.</p>';
    const state = view === "renewal" ? (type === "license" ? "pending" : "verified") : view;
    const [label, style, symbol] = statuses[state];
    let result = '<div class="pf-version"><div class="pf-version-head"><h3>Bản nộp mới nhất</h3><span class="badge ' +
      style + '">' + icon(symbol, 15) + label + '</span></div>' + documentMeta(type) + '</div>';
    if (state === "rejected") result += rejection(type === "identity" ? "ILLEGIBLE" : "MISSING_SIDE", type);
    if (view === "renewal" && type === "license") {
      result += '<div class="pf-earlier"><h3>' + icon("shield", 18) + 'Bản cũ đã xác minh</h3>' +
        documentMeta(type, "old") +
        '<p>Bản này vẫn dùng được đến khi bản mới được xác minh hoặc đến ngày hết hạn, tùy mốc nào đến trước.</p>' +
        '<p>Bản đã xác minh chưa có ngày cấp. Hãy nộp lại giấy phép lái xe có ngày cấp để đặt xe.</p></div>';
    }
    return result;
  }

  function field(label, name, type = "text", value = "") {
    return '<label class="pf-field">' + label +
      '<input type="' + type + '" name="' + name + '" value="' + value + '" required autocomplete="off"></label>';
  }

  function documentForm(type) {
    const isIdentity = type === "identity";
    return '<form data-pf-doc-form="' + type + '" class="pf-form" hidden autocomplete="off">' +
      '<h3>Nộp ' + documents[type].short + '</h3><div class="pf-form-grid">' +
      field(isIdentity ? "Số CCCD" : "Số GPLX", "number") +
      (isIdentity
        ? field("Họ và tên", "fullName") + field("Ngày sinh", "birthDate", "date")
        : field("Hạng GPLX", "licenseClass") + field("Ngày cấp", "issuedOn", "date")) +
      field("Ngày hết hạn", "expiresOn", "date") + '</div>' +
      (isIdentity ? "" : '<label class="pf-checkbox"><input type="checkbox" name="automaticOnly"> GPLX chỉ cho phép lái xe số tự động</label>') +
      '<p>Chọn ảnh rõ nét của hai mặt. Dùng JPEG, PNG hoặc HEIC, tối đa 5 MB mỗi ảnh.</p>' +
      '<div class="pf-form-grid">' +
      ["Ảnh mặt trước", "Ảnh mặt sau"].map((label, i) => '<div class="pf-photo"><label class="pf-field">' + label +
        '<input name="photo' + i + '" type="file" required accept="image/jpeg,image/png,image/heic,.jpg,.jpeg,.png,.heic"></label>' +
        '<p class="pf-photo-info" role="status"></p><img hidden alt="Xem trước ' + label.toLowerCase() + '"></div>').join("") +
      '</div><div class="pf-samples">' + button("sample-photos", icon("image", 17) + "Dùng hai ảnh mẫu") +
      '</div><div class="pf-actions"><button type="submit" class="btn primary">Nộp giấy tờ</button>' +
      button("close-doc", "Đóng biểu mẫu") + '</div></form>';
  }

  const profileSections = [
    ["account", "Tài khoản của tôi", "user", "profile"],
    ["docs", "Giấy tờ", "file-text", "none"],
    ["bank", "Tài khoản ngân hàng", "bank", "saved"],
  ];

  function accountLayout(page, title, blurb, contents, action = "") {
    const navigation = profileSections.map(([slug, label, glyph, state]) =>
      '<a href="' + slug + '.html?state=' + state + '" ' + (page === slug ? 'aria-current="page"' : "") + '>' +
      icon(glyph, 18) + '<span>' + label + '</span></a>'
    ).join("");
    return '<div class="pf-workspace"><nav class="pf-rail" aria-label="Hồ sơ khách thuê">' +
      '<p>Hồ sơ khách thuê</p>' + navigation + '</nav>' +
      '<section class="pf-panel" aria-labelledby="pf-title"><header class="pf-heading"><div>' +
      '<h1 id="pf-title">' + title + '</h1><p>' + blurb + '</p></div>' + action + '</header>' +
      '<p class="pf-live" role="status" aria-live="polite"></p>' + contents + '</section></div>';
  }

  function documentCard(type, view) {
    const doc = documents[type];
    return '<section class="pf-record" data-pf-doc="' + type + '" aria-labelledby="pf-' + type + '">' +
      '<header class="pf-record-head">' + iconPlate(doc.icon) + '<h2 id="pf-' + type + '">' + doc.title + '</h2>' +
      button("open-doc", icon("upload", 16) + (view === "none" ? "Nộp " + doc.short : "Nộp bản " + doc.short + " mới")) +
      '</header><div data-pf-version>' + documentBody(type, view) + '</div>' + documentForm(type) + '</section>';
  }

  function docsScreen(state) {
    const view = ["pending", "verified", "rejected", "renewal"].includes(state) ? state : "none";
    return accountLayout("docs", "Giấy tờ", "Nộp giấy tờ của bạn và theo dõi kết quả xác minh.",
      '<div class="pf-sheet">' + documentCard("identity", view) + documentCard("license", view) + '</div>',
      button("refresh-docs", icon("refresh", 16) + "Cập nhật trạng thái"));
  }

  function bankForm() {
    return '<form data-pf-bank-form class="pf-form" autocomplete="off"><div class="pf-bank-inputs">' +
      Object.entries(bankLabels).map(([key, label]) => field(label, key)).join("") +
      '</div><div class="pf-actions"><button type="submit" class="btn primary">Lưu tài khoản</button>' +
      button("cancel-bank", "Huỷ") + '</div></form>';
  }

  function bankView(empty) {
    const info = empty
      ? '<p class="pf-empty-line">Bạn chưa đăng ký tài khoản ngân hàng.</p>'
      : keyedList(Object.entries(bankLabels).map(([key, label]) => [label, '<span data-pf-bank="' + key + '">' + bankFixture[key] + '</span>']), "pf-bank-fields");
    return info + '<div class="pf-actions">' +
      button("edit-bank", empty ? "Đăng ký tài khoản" : "Cập nhật tài khoản", "primary") + '</div>';
  }

  function bankScreen(state) {
    const empty = state === "empty";
    return accountLayout("bank", "Tài khoản ngân hàng", "Khoản hoàn tiền sẽ chuyển về tài khoản đã đăng ký.",
      '<div class="pf-sheet pf-bank-sheet"><div class="pf-sheet-heading">' + iconPlate("bank") +
      '<h2>Tài khoản nhận tiền hoàn</h2></div><div data-pf-bank-body data-pf-empty="' + empty + '">' +
      (state === "edit" ? bankForm() : bankView(empty)) + '</div></div>');
  }

  function accountScreen() {
    const contacts = [["Mã tài khoản", "TK-DEMO01"], ["Số điện thoại", "+84 000 000 000"],
      ["Vai trò", "Khách thuê"], ["Chi nhánh", "Chưa được gán"]];
    const terms = [["Phiên bản điều khoản", "local-test-v1"], ["Đồng ý lúc", "09:00 · 10/12/2026"]];
    const contents = '<div class="pf-sheet pf-account-sheet"><section><div class="pf-sheet-heading">' + iconPlate("user") +
      '<h2>Thông tin tài khoản</h2></div>' + keyedList(contacts, "pf-identity-fields") + '</section>' +
      '<section><div class="pf-sheet-heading">' + iconPlate("check") + '<h2>Đồng ý điều khoản</h2></div>' +
      keyedList(terms) + '</section></div>';
    return accountLayout("account", "Tài khoản của tôi", "Thông tin dùng cho các chuyến đi của bạn.", contents,
      link("home.html?state=daily&auth=guest", "Đăng xuất"));
  }

  function systemScreen(state) {
    let title = "Đăng nhập";
    let detail = '<p>Khách thuê đăng nhập bằng mã SMS. Bản xem thử sẽ mở một phiên khách mẫu.</p>';
    let glyph = "lock";
    let action = link(window.Ares.callbackHref, "Đăng nhập bằng số điện thoại" + icon("arrow-right", 17), "primary");
    if (state === "notfound") {
      title = "Không tìm thấy trang";
      detail = "";
      glyph = "map-pin";
      action = link("home.html?state=daily", "Về trang tìm xe" + icon("arrow-right", 17), "primary");
    } else if (state === "session" || state === "callback") {
      title = state === "session" ? "Đang kiểm tra phiên đăng nhập…" : "Đang trở về trang trước…";
      glyph = "clock";
      detail = "";
      action = "";
    } else if (state === "error") {
      detail = '<div class="pf-session-error" role="alert">' + icon("alert-circle", 20) +
        '<div><p>Hệ thống gặp lỗi. Vui lòng thử lại sau.</p><small>Mã truy vết DEMO-ARE-001</small></div></div>';
    }
    const status = state === "session" || state === "callback";
    return '<section class="pf-system pf-sheet" aria-labelledby="pf-system-title"><div class="pf-system-top">' +
      iconPlate(glyph) + (state === "notfound" ? '<span class="pf-error-code">404</span>' : "") +
      '</div><div class="pf-system-message"' + (status ? ' role="status"' : '') + '><h1 id="pf-system-title">' +
      title + '</h1>' + detail + '</div>' + (action ? '<div class="pf-system-action">' + action + '</div>' : '') + '</section>';
  }

  window.renderProfile = (page, state) => {
    if (page === "docs") return docsScreen(state);
    if (page === "bank") return bankScreen(state);
    if (page === "account") return accountScreen();
    return systemScreen(state);
  };

  function showBankValues(body, editing) {
    const account = savedAccounts.has(body) ? savedAccounts.get(body)
      : body.dataset.pfEmpty === "true" ? null : bankFixture;
    body.innerHTML = editing ? bankForm() : bankView(account === null);
    if (account) {
      Object.keys(bankLabels).forEach(key => {
        if (editing) body.querySelector('input[name="' + key + '"]').value = account[key];
        else body.querySelector('[data-pf-bank="' + key + '"]').textContent = account[key];
      });
    }
  }

  function clearPhoto(photo) {
    const input = photo.querySelector("input");
    const image = photo.querySelector("img");
    const previous = previews.get(photo);
    if (previous) URL.revokeObjectURL(previous);
    previews.delete(photo);
    image.hidden = true;
    image.removeAttribute("src");
    photo.querySelector(".pf-photo-info").textContent = "";
    input.required = true;
    input.setCustomValidity("");
  }

  function photoType(file) {
    const type = file.type.toLowerCase();
    if (["image/jpeg", "image/png", "image/heic"].includes(type)) return type;
    if (type === "image/heif" && /\.heic$/i.test(file.name)) return "image/heic";
    if (!type || type === "application/octet-stream") {
      if (/\.jpe?g$/i.test(file.name)) return "image/jpeg";
      if (/\.png$/i.test(file.name)) return "image/png";
      if (/\.heic$/i.test(file.name)) return "image/heic";
    }
    return "";
  }

  function previewFile(input) {
    const photo = input.closest(".pf-photo");
    clearPhoto(photo);
    const file = input.files[0];
    if (!file) return;
    const message = photo.querySelector(".pf-photo-info");
    const type = photoType(file);
    if (!type || !file.size || file.size > 5000000) {
      input.value = "";
      message.textContent = file.size > 5000000 ? "Ảnh vượt quá 5 MB." : "Chọn một ảnh JPEG, PNG hoặc HEIC hợp lệ.";
      input.setCustomValidity(message.textContent);
      return;
    }
    const image = photo.querySelector("img");
    const url = URL.createObjectURL(type === file.type ? file : new Blob([file], { type }));
    previews.set(photo, url);
    image.onerror = () => {
      image.hidden = true;
      message.textContent = "Trình duyệt chưa xem trước được ảnh này. Bạn vẫn có thể nộp tệp.";
    };
    image.src = url;
    image.hidden = false;
  }

  document.addEventListener("ares:ready", ({ detail }) => {
    if (detail.page === "bank" && detail.state === "edit") {
      showBankValues(document.querySelector("[data-pf-bank-body]"), true);
    }
    if (detail.page === "system" && detail.state === "callback" &&
        new URLSearchParams(location.search).get("demo") === "1") {
      window.setTimeout(() => location.replace(window.Ares.nextHref), 900);
    }
  });

  document.addEventListener("click", event => {
    const trigger = event.target.closest("[data-pf-action]");
    if (!trigger) return;
    const action = trigger.dataset.pfAction;
    const card = trigger.closest("[data-pf-doc]");
    const panel = trigger.closest(".pf-panel");
    if (action === "refresh-docs") {
      const notice = panel.querySelector(".pf-live");
      notice.textContent = "Đang tải trạng thái giấy tờ…";
      window.setTimeout(() => { notice.textContent = "Trạng thái giấy tờ đã được cập nhật."; }, 650);
    }
    if (action === "open-doc" || action === "close-doc") {
      const form = card.querySelector("form");
      const opening = action === "open-doc";
      if (opening) {
        panel.querySelector(".pf-live").textContent = "";
        panel.querySelectorAll("[data-pf-doc-form]").forEach(other => { other.hidden = true; });
      } else {
        form.reset();
        form.querySelectorAll(".pf-photo").forEach(clearPhoto);
      }
      form.hidden = !opening;
      panel.querySelectorAll('[data-pf-action="open-doc"]').forEach(other => { other.hidden = opening; });
      (opening ? form.querySelector("input") : card.querySelector('[data-pf-action="open-doc"]')).focus();
    }
    if (action === "sample-photos") {
      trigger.closest("form").querySelectorAll(".pf-photo").forEach((photo, index) => {
        clearPhoto(photo);
        const input = photo.querySelector("input");
        input.value = "";
        input.required = false;
        photo.querySelector(".pf-photo-info").textContent = index ? "Đã chọn ảnh mẫu mặt sau." : "Đã chọn ảnh mẫu mặt trước.";
      });
    }
    if (action === "edit-bank" || action === "cancel-bank") {
      const body = trigger.closest("[data-pf-bank-body]");
      const editing = action === "edit-bank";
      panel.querySelector(".pf-live").textContent = "";
      showBankValues(body, editing);
      body.querySelector(editing ? "input" : "button").focus();
    }
  });

  document.addEventListener("change", event => {
    if (event.target.matches(".pf-photo input")) previewFile(event.target);
    const selector = event.target.closest("[data-pf-reason]");
    if (selector) {
      selector.closest(".pf-rejection").querySelector("[data-guidance]").textContent = reasons[selector.value][1];
    }
  });

  document.addEventListener("submit", event => {
    const form = event.target;
    if (form.matches("[data-pf-doc-form]")) {
      event.preventDefault();
      const type = form.dataset.pfDocForm;
      const panel = form.closest(".pf-panel");
      const card = form.closest("[data-pf-doc]");
      let earlier = card.querySelector(".pf-earlier");
      if (!earlier && card.querySelector(".pf-version .badge.ok")) {
        const metadata = card.querySelector(".pf-version dl");
        earlier = document.createElement("div");
        earlier.className = "pf-earlier";
        earlier.innerHTML = '<h3>' + icon("shield", 18) + 'Bản cũ đã xác minh</h3><p>Bản này vẫn dùng được đến khi bản mới được xác minh hoặc đến ngày hết hạn, tùy mốc nào đến trước.</p>';
        earlier.insertBefore(metadata, earlier.querySelector("p"));
      }
      const version = card.querySelector("[data-pf-version]");
      version.innerHTML = documentBody(type, "pending");
      const code = "GT-" + (type === "identity" ? "ID" : "DL") + String(++demoSubmission + 1000);
      const values = new FormData(form);
      const entries = version.querySelectorAll("dl dd");
      const displayDate = value => value.split("-").reverse().join("/");
      entries[0].textContent = code;
      entries[1].textContent = new Intl.DateTimeFormat("vi-VN", {
        timeZone: "Asia/Ho_Chi_Minh", day: "2-digit", month: "2-digit", year: "numeric",
      }).format(new Date());
      if (type === "license") entries[2].textContent = displayDate(values.get("issuedOn"));
      entries[entries.length - 1].textContent = displayDate(values.get("expiresOn"));
      if (earlier) version.append(earlier);
      form.hidden = true;
      panel.querySelectorAll('[data-pf-action="open-doc"]').forEach(button => { button.hidden = false; });
      const next = card.querySelector('[data-pf-action="open-doc"]');
      next.innerHTML = icon("upload", 18) + "Nộp bản " + documents[type].short + " mới";
      next.focus();
      form.reset();
      form.querySelectorAll(".pf-photo").forEach(clearPhoto);
      panel.querySelector(".pf-live").textContent = "Đã nộp " + documents[type].short + " (" + code + "). Hãy theo dõi kết quả xác minh tại đây.";
    }
    if (form.matches("[data-pf-bank-form]")) {
      event.preventDefault();
      const values = new FormData(form);
      const body = form.closest("[data-pf-bank-body]");
      const notice = form.closest(".pf-panel").querySelector(".pf-live");
      savedAccounts.set(body, Object.fromEntries(values));
      showBankValues(body, false);
      notice.textContent = "Đã lưu tài khoản ngân hàng.";
      body.querySelector("button").focus();
    }
  });
})();
