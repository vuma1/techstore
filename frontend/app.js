const FREE_SHIPPING_THRESHOLD = 2_000_000;
const STANDARD_SHIPPING_FEE = 30_000;

const HERO_SLIDES = [
  {
    image: "https://images.unsplash.com/photo-1498049794561-7780e7231661?auto=format&fit=crop&w=1400&q=88",
    noteTitle: "Thiết kế tinh tế",
    noteSub: "Đẹp trong từng chi tiết",
    badgeTitle: "Chính hãng 100%",
    badgeSub: "Bảo hành toàn quốc"
  },
  {
    image: "https://images.unsplash.com/photo-1517336714731-489689fd1ca8?auto=format&fit=crop&w=1400&q=88",
    noteTitle: "Hiệu năng vượt trội",
    noteSub: "Sẵn sàng cho mọi tác vụ sáng tạo",
    badgeTitle: "Laptop thế hệ mới",
    badgeSub: "Tồn kho đồng bộ thời gian thực"
  },
  {
    image: "https://images.unsplash.com/photo-1505740420928-5e560c06d30e?auto=format&fit=crop&w=1400&q=88",
    noteTitle: "Âm thanh sống động",
    noteSub: "Chống ồn chủ động chuẩn studio",
    badgeTitle: "Miễn phí vận chuyển",
    badgeSub: "Cho đơn từ 2.000.000₫"
  },
  {
    image: "https://images.unsplash.com/photo-1523275335684-37898b6baf30?auto=format&fit=crop&w=1400&q=88",
    noteTitle: "Phụ kiện thông minh",
    noteSub: "Gọn nhẹ cho nhịp sống hiện đại",
    badgeTitle: "Đổi trả 7 ngày",
    badgeSub: "Hỗ trợ khách hàng tận tâm"
  }
];

const state = {
  products: [],
  allProductsCache: [],
  categories: [],
  category: "",
  query: "",
  sort: "",
  inStockOnly: false,
  cart: JSON.parse(localStorage.getItem("techstore.cart") || "[]"),
  token: localStorage.getItem("techstore.token") || "",
  user: JSON.parse(localStorage.getItem("techstore.user") || "null"),
  googleClientId: "",
  googleConfigured: false,
  googleButtonRendered: false,
  customerOrders: [],
  customerOrderFilter: "ALL",
  heroSlide: 0,
  detailProduct: null,
  detailQty: 1,
  activeQrOrderId: null,
  activeQrAmountRaw: 0
};

const byId = (id) => document.getElementById(id);
let toastTimer;
let heroTimer;

function escapeHtml(value) {
  return String(value ?? "").replace(/[&<>"']/g, (character) => ({
    "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;"
  })[character]);
}

function safeImage(value) {
  try {
    const url = new URL(value, window.location.origin);
    return url.protocol === "https:" ? url.href : "";
  } catch {
    return "";
  }
}

function money(value) {
  return new Intl.NumberFormat("vi-VN", {
    style: "currency", currency: "VND", maximumFractionDigits: 0
  }).format(Number(value) || 0);
}

function calcShipping(subtotal) {
  if (subtotal <= 0) return 0;
  return subtotal >= FREE_SHIPPING_THRESHOLD ? 0 : STANDARD_SHIPPING_FEE;
}

function toast(message, isError = false) {
  const element = byId("toast");
  element.textContent = message;
  element.classList.toggle("error", isError);
  element.classList.add("visible");
  window.clearTimeout(toastTimer);
  toastTimer = window.setTimeout(() => element.classList.remove("visible"), 3400);
}

async function request(path, options = {}) {
  const headers = new Headers(options.headers || {});
  if (state.token) headers.set("Authorization", `Bearer ${state.token}`);
  if (options.body) headers.set("Content-Type", "application/json");
  let response;
  try {
    response = await fetch(path, { ...options, headers });
  } catch {
    throw new Error("Không thể kết nối máy chủ. Hãy kiểm tra dịch vụ và thử lại.");
  }
  const contentType = response.headers.get("content-type") || "";
  const result = contentType.includes("application/json") ? await response.json() : null;
  if (!response.ok) {
    if (response.status === 401 && state.token) clearSession();
    throw new Error(result?.detail || result?.message || `Yêu cầu thất bại (${response.status}).`);
  }
  return result;
}

function persistCart() {
  localStorage.setItem("techstore.cart", JSON.stringify(state.cart));
  renderCart();
}

function clearSession() {
  state.token = "";
  state.user = null;
  localStorage.removeItem("techstore.token");
  localStorage.removeItem("techstore.user");
  if (window.google?.accounts?.id) {
    window.google.accounts.id.disableAutoSelect();
  }
  renderAccount();
}

function renderHero() {
  const slide = HERO_SLIDES[state.heroSlide];
  byId("hero-image").style.backgroundImage = `url("${slide.image}")`;
  byId("hero-note-title").textContent = slide.noteTitle;
  byId("hero-note-sub").textContent = slide.noteSub;
  byId("hero-badge-title").textContent = slide.badgeTitle;
  byId("hero-badge-sub").textContent = slide.badgeSub;
  byId("hero-index").innerHTML = `0${state.heroSlide + 1} <i>/ 0${HERO_SLIDES.length}</i>`;
}

function stepHero(delta) {
  state.heroSlide = (state.heroSlide + delta + HERO_SLIDES.length) % HERO_SLIDES.length;
  renderHero();
  resetHeroTimer();
}

function resetHeroTimer() {
  window.clearInterval(heroTimer);
  heroTimer = window.setInterval(() => stepHero(1), 6500);
}

function renderAccount() {
  const button = byId("account-open");
  button.setAttribute("aria-label", state.user ? `Tài khoản ${state.user.fullName}` : "Đăng nhập Google");
  button.title = state.user ? `${state.user.fullName} (${state.user.email})` : "Đăng nhập bằng Google";
  if (state.user) {
    const avatarUrl = safeImage(state.user.picture);
    button.innerHTML = avatarUrl
      ? `<img class="account-avatar-sm" src="${escapeHtml(avatarUrl)}" alt="" referrerpolicy="no-referrer">`
      : `<span class="account-initial">${escapeHtml(state.user.fullName.slice(0, 1).toUpperCase())}</span>`;
  } else {
    button.innerHTML = '<svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="12" cy="8" r="3.5"></circle><path d="M5 20a7 7 0 0 1 14 0"></path></svg>';
  }
}

async function handleGoogleCredential(googleResponse) {
  if (!googleResponse?.credential) {
    toast("Không nhận được thông tin xác thực từ Google.", true);
    return;
  }
  try {
    const account = await request("/api/auth/google", {
      method: "POST",
      body: JSON.stringify({ credential: googleResponse.credential })
    });
    state.token = account.accessToken;
    state.user = {
      email: account.email,
      fullName: account.fullName,
      picture: account.picture || ""
    };
    localStorage.setItem("techstore.token", state.token);
    localStorage.setItem("techstore.user", JSON.stringify(state.user));
    byId("auth-dialog").close();
    renderAccount();
    toast(`Xin chào ${account.fullName}!`);
  } catch (error) {
    toast(error.message, true);
  }
}

function ensureGoogleButton() {
  const notice = byId("google-config-notice");
  const wrap = byId("google-signin-wrap");
  if (!state.googleConfigured || !state.googleClientId) {
    wrap.classList.add("hidden");
    notice.classList.remove("hidden");
    return;
  }
  notice.classList.add("hidden");
  wrap.classList.remove("hidden");
  if (state.googleButtonRendered) return;
  if (!window.google?.accounts?.id) {
    window.setTimeout(ensureGoogleButton, 250);
    return;
  }
  window.google.accounts.id.initialize({
    client_id: state.googleClientId,
    callback: handleGoogleCredential,
    ux_mode: "popup"
  });
  const target = byId("google-signin-button");
  target.innerHTML = "";
  window.google.accounts.id.renderButton(target, {
    theme: "outline",
    size: "large",
    shape: "pill",
    text: "signin_with",
    locale: "vi",
    width: 320
  });
  state.googleButtonRendered = true;
}

async function loadAuthConfig() {
  try {
    const config = await request("/api/auth/config");
    state.googleClientId = config.googleClientId || "";
    state.googleConfigured = Boolean(config.configured && state.googleClientId);
    if (state.googleConfigured) {
      ensureGoogleButton();
    }
  } catch {
    state.googleConfigured = false;
  }
}

function renderCategories() {
  const categories = ["Tất cả", ...state.categories];
  byId("category-list").innerHTML = categories.map((category) => {
    const value = category === "Tất cả" ? "" : category;
    return `<button class="category-chip ${state.category === value ? "active" : ""}" type="button" data-category="${escapeHtml(value)}">${escapeHtml(category)}</button>`;
  }).join("");
}

function updateFilterUi() {
  const hasFilter = Boolean(state.category || state.query || state.sort || state.inStockOnly);
  byId("clear-filters").classList.toggle("hidden", !hasFilter);
  byId("catalog-count").textContent = `${state.products.length} sản phẩm`;
}

function stockBadge(stock) {
  if (stock <= 0) return '<span class="product-badge out">Tạm hết hàng</span>';
  if (stock <= 5) return `<span class="product-badge low">Chỉ còn ${stock}</span>`;
  return `<span class="product-badge">Còn ${stock} sản phẩm</span>`;
}

function renderProducts() {
  const products = state.products;
  updateFilterUi();
  byId("empty-state").classList.toggle("hidden", products.length > 0);
  byId("product-grid").innerHTML = products.map((product) => {
    const image = safeImage(product.imageUrl);
    const quantity = state.cart.find((item) => item.product.id === product.id)?.quantity || 0;
    const unavailable = product.stock <= quantity;
    return `<article class="product-card">
      <div class="product-image-wrap" data-detail="${product.id}" role="button" tabindex="0" aria-label="Xem chi tiết ${escapeHtml(product.name)}">
        ${image ? `<img class="product-image" src="${escapeHtml(image)}" alt="${escapeHtml(product.name)}" loading="lazy">` : ""}
        ${stockBadge(product.stock)}
      </div>
      <div class="product-info">
        <span class="product-category">${escapeHtml(product.category)}</span>
        <button class="product-title-btn" type="button" data-detail="${product.id}" title="${escapeHtml(product.name)}">${escapeHtml(product.name)}</button>
        <p class="product-description">${escapeHtml(product.description)}</p>
        <div class="product-bottom">
          <span class="product-price">${money(product.price)}</span>
          <button class="add-button ${quantity > 0 ? "in-cart" : ""}" type="button" data-add="${product.id}" aria-label="Thêm ${escapeHtml(product.name)} vào giỏ" ${unavailable ? "disabled" : ""}>
            ${product.stock <= 0 ? "Hết" : quantity > 0 ? `${quantity} +` : "+"}
          </button>
        </div>
      </div>
    </article>`;
  }).join("");
}

function renderCart() {
  const totalCount = state.cart.reduce((sum, item) => sum + item.quantity, 0);
  const subtotal = state.cart.reduce((sum, item) => sum + Number(item.product.price) * item.quantity, 0);
  const shipping = calcShipping(subtotal);
  const grandTotal = subtotal + shipping;

  byId("cart-count").textContent = String(totalCount);
  byId("cart-subtotal").textContent = money(subtotal);
  byId("cart-shipping").textContent = subtotal === 0 ? "0₫" : shipping === 0 ? "Miễn phí" : money(shipping);
  byId("cart-total").textContent = money(grandTotal);

  const meter = byId("shipping-meter");
  if (subtotal > 0) {
    meter.classList.remove("hidden");
    const pct = Math.min(100, Math.round((subtotal / FREE_SHIPPING_THRESHOLD) * 100));
    byId("shipping-meter-fill").style.width = `${pct}%`;
    const remaining = FREE_SHIPPING_THRESHOLD - subtotal;
    byId("shipping-meter-text").textContent = remaining <= 0
      ? "Chúc mừng! Đơn hàng của bạn được miễn phí giao hàng."
      : `Mua thêm ${money(remaining)} để được miễn phí giao hàng (tiết kiệm ${money(STANDARD_SHIPPING_FEE)}).`;
  } else {
    meter.classList.add("hidden");
  }

  byId("cart-items").innerHTML = state.cart.length
    ? state.cart.map(({ product, quantity }) => {
      const image = safeImage(product.imageUrl);
      return `<div class="cart-line">
        ${image ? `<img src="${escapeHtml(image)}" alt="" loading="lazy">` : "<div></div>"}
        <div>
          <h3>${escapeHtml(product.name)}</h3>
          <strong>${money(product.price)}</strong>
          <div class="quantity-control">
            <button type="button" data-quantity="${product.id}" data-change="-1" aria-label="Giảm số lượng">−</button>
            <span>${quantity}</span>
            <button type="button" data-quantity="${product.id}" data-change="1" aria-label="Tăng số lượng" ${quantity >= product.stock ? "disabled" : ""}>+</button>
          </div>
        </div>
        <button class="cart-remove" type="button" data-remove="${product.id}">Xóa</button>
      </div>`;
    }).join("")
    : '<div class="cart-empty">Giỏ hàng đang trống.<br>Hãy chọn thêm một thiết bị công nghệ bạn yêu thích nhé!</div>';
  byId("checkout-button").disabled = state.cart.length === 0;
}

async function loadCatalog(refreshCategories = false) {
  const params = new URLSearchParams();
  if (state.category) params.set("category", state.category);
  if (state.query) params.set("q", state.query);
  if (state.sort) params.set("sort", state.sort);
  if (state.inStockOnly) params.set("inStockOnly", "true");
  try {
    const [products, categories] = await Promise.all([
      request(`/api/products?${params}`),
      refreshCategories || !state.categories.length
        ? request("/api/categories")
        : Promise.resolve(state.categories)
    ]);
    state.products = products;
    if (!state.category && !state.query && !state.inStockOnly) {
      state.allProductsCache = products;
    }
    state.categories = categories;
    for (const entry of state.cart) {
      const latest = products.find((p) => p.id === entry.product.id);
      if (latest) {
        entry.product = latest;
        if (entry.quantity > latest.stock && latest.stock > 0) {
          entry.quantity = latest.stock;
        }
      }
    }
    renderCategories();
    renderProducts();
    renderCart();
  } catch (error) {
    byId("product-grid").innerHTML = `<div class="loading-card">${escapeHtml(error.message)}</div>`;
    toast(error.message, true);
  }
}

async function openProductDetail(productId) {
  const dialog = byId("product-detail-dialog");
  const body = byId("product-detail-body");
  body.innerHTML = '<div class="loading-card">Đang tải thông tin sản phẩm...</div>';
  if (!dialog.open) dialog.showModal();
  try {
    const product = await request(`/api/products/${productId}`);
    state.detailProduct = product;
    const inCart = state.cart.find((item) => item.product.id === product.id)?.quantity || 0;
    const maxAddable = Math.max(0, product.stock - inCart);
    state.detailQty = maxAddable > 0 ? 1 : 0;

    const image = safeImage(product.imageUrl);
    const pool = state.allProductsCache.length ? state.allProductsCache : state.products;
    const related = pool.filter((p) => p.category === product.category && p.id !== product.id).slice(0, 3);
    const stockClass = product.stock <= 0 ? "out" : product.stock <= 5 ? "low" : "ok";
    const stockLabel = product.stock <= 0 ? "Tạm hết hàng" : `Còn ${product.stock} sản phẩm trong kho`;
    const freeShipText = Number(product.price) >= FREE_SHIPPING_THRESHOLD
      ? "✓ Sản phẩm này đủ điều kiện miễn phí giao hàng"
      : `Miễn phí giao hàng cho đơn từ ${money(FREE_SHIPPING_THRESHOLD)}`;

    body.innerHTML = `
      <div class="detail-grid">
        <div class="detail-image-box">
          ${image ? `<img src="${escapeHtml(image)}" alt="${escapeHtml(product.name)}">` : ""}
        </div>
        <div>
          <div class="detail-meta-row">
            <span class="detail-pill">${escapeHtml(product.category)}</span>
            <span class="detail-pill ${stockClass}">${stockLabel}</span>
          </div>
          <h2 class="detail-title">${escapeHtml(product.name)}</h2>
          <div class="detail-price">${money(product.price)}</div>
          <div class="detail-ship-note">${freeShipText}</div>
          <p class="detail-desc">${escapeHtml(product.description)}</p>
          <div class="detail-buy-row">
            <div class="detail-qty">
              <button type="button" id="detail-qty-minus" ${maxAddable <= 0 ? "disabled" : ""}>−</button>
              <span id="detail-qty-val">${state.detailQty}</span>
              <button type="button" id="detail-qty-plus" ${maxAddable <= 0 ? "disabled" : ""}>+</button>
            </div>
            <button type="button" id="detail-add-cart" class="button button-dark" ${maxAddable <= 0 ? "disabled" : ""}>
              ${maxAddable <= 0 ? (product.stock <= 0 ? "Tạm hết hàng" : "Đã đạt tối đa trong giỏ") : "Thêm vào giỏ hàng"}
            </button>
            <button type="button" id="detail-buy-now" class="button button-light" ${maxAddable <= 0 ? "disabled" : ""}>
              Mua ngay
            </button>
          </div>
        </div>
      </div>
      ${related.length ? `
        <div class="detail-related">
          <h3>Sản phẩm cùng danh mục</h3>
          <div class="related-grid">
            ${related.map((item) => {
              const relImg = safeImage(item.imageUrl);
              return `<button type="button" class="related-card" data-detail="${item.id}">
                ${relImg ? `<img src="${escapeHtml(relImg)}" alt="">` : ""}
                <div><strong>${escapeHtml(item.name)}</strong><small>${money(item.price)}</small></div>
              </button>`;
            }).join("")}
          </div>
        </div>` : ""}
    `;
  } catch (error) {
    body.innerHTML = `<div class="loading-card">${escapeHtml(error.message)}</div>`;
  }
}

function addToCart(productId, count = 1, sourceProduct = null) {
  const product = sourceProduct || state.products.find((item) => item.id === Number(productId))
    || state.allProductsCache.find((item) => item.id === Number(productId));
  if (!product) return false;
  const existing = state.cart.find((item) => item.product.id === product.id);
  const currentQty = existing ? existing.quantity : 0;
  if (currentQty + count > product.stock) {
    toast("Số lượng trong giỏ đã đạt tồn kho hiện có.", true);
    return false;
  }
  if (existing) {
    existing.product = product;
    existing.quantity += count;
  } else {
    state.cart.push({ product, quantity: count });
  }
  persistCart();
  renderProducts();
  toast(`Đã thêm ${count > 1 ? `${count} × ` : ""}${product.name} vào giỏ hàng.`);
  return true;
}

function openAuthModal() {
  ensureGoogleButton();
  byId("auth-dialog").showModal();
}

function openAccountDialog() {
  if (!state.user) {
    openAuthModal();
    return;
  }
  const avatarBox = byId("account-avatar-lg");
  const avatarUrl = safeImage(state.user.picture);
  avatarBox.innerHTML = avatarUrl
    ? `<img src="${escapeHtml(avatarUrl)}" alt="" referrerpolicy="no-referrer">`
    : escapeHtml(state.user.fullName.slice(0, 1).toUpperCase());
  byId("account-display-name").textContent = state.user.fullName;
  byId("account-display-email").textContent = state.user.email;
  byId("account-dialog").showModal();
}

function renderCheckoutSummary() {
  const itemCount = state.cart.reduce((sum, item) => sum + item.quantity, 0);
  const subtotal = state.cart.reduce((sum, item) => sum + Number(item.product.price) * item.quantity, 0);
  const shipping = calcShipping(subtotal);
  const grandTotal = subtotal + shipping;
  byId("checkout-items-count").textContent = `${itemCount} món`;
  byId("checkout-items").innerHTML = state.cart.map(({ product, quantity }) =>
    `<div class="checkout-item"><span>${escapeHtml(product.name)} × ${quantity}</span><strong>${money(Number(product.price) * quantity)}</strong></div>`
  ).join("");
  byId("checkout-subtotal").textContent = money(subtotal);
  byId("checkout-shipping").textContent = shipping === 0 ? "Miễn phí" : money(shipping);
  byId("checkout-total").textContent = money(grandTotal);
}

function openCheckout() {
  if (!state.user) {
    byId("cart-dialog").close();
    openAuthModal();
    toast("Vui lòng đăng nhập bằng Google để hoàn tất đặt hàng.");
    return;
  }
  if (!state.cart.length) return;
  if (!byId("recipient-name").value) {
    byId("recipient-name").value = state.user.fullName;
  }
  renderCheckoutSummary();
  byId("cart-dialog").close();
  byId("checkout-dialog").showModal();
}

function showQrModal(orderId, vietQr) {
  if (!vietQr) return;
  state.activeQrOrderId = orderId;
  state.activeQrAmountRaw = vietQr.amount || 0;
  byId("qr-order-title").textContent = `Thanh toán đơn #${orderId}`;
  const qrImgUrl = safeImage(vietQr.qrImageUrl);
  byId("qr-image").src = qrImgUrl || "";
  byId("qr-bank").textContent = `${vietQr.bankName} (${vietQr.bankId})`;
  byId("qr-account-name").textContent = vietQr.accountName;
  byId("qr-account-no").textContent = vietQr.accountNo;
  byId("qr-amount").textContent = money(vietQr.amount);
  byId("qr-content").textContent = vietQr.transferContent;
  const dialog = byId("qr-dialog");
  if (!dialog.open) dialog.showModal();
}

async function openOrderQr(orderId) {
  try {
    const vietQr = await request(`/api/orders/${orderId}/qr`);
    showQrModal(orderId, vietQr);
  } catch (error) {
    toast(error.message, true);
  }
}

async function confirmQrPayment() {
  if (!state.activeQrOrderId) return;
  const btn = byId("qr-confirm-btn");
  btn.disabled = true;
  try {
    const updated = await request(`/api/orders/${state.activeQrOrderId}/confirm-payment`, {
      method: "POST"
    });
    byId("qr-dialog").close();
    toast(`Đã xác nhận thanh toán cho đơn hàng #${updated.id}!`);
    if (byId("orders-dialog").open) {
      await openOrders();
    }
  } catch (error) {
    toast(error.message, true);
  } finally {
    btn.disabled = false;
  }
}

async function checkout(event) {
  event.preventDefault();
  if (!state.user) {
    byId("checkout-dialog").close();
    openAuthModal();
    toast("Phiên đăng nhập đã hết. Vui lòng đăng nhập lại.");
    return;
  }
  const form = byId("checkout-form");
  const formData = new FormData(form);
  const paymentMethod = formData.get("paymentMethod");
  const purchasedItems = state.cart.map(({ product, quantity }) => ({ product, quantity }));
  const button = byId("checkout-submit");
  button.disabled = true;
  try {
    const order = await request("/api/orders", {
      method: "POST",
      body: JSON.stringify({
        items: purchasedItems.map(({ product, quantity }) => ({
          productId: product.id,
          quantity
        })),
        recipientName: formData.get("recipientName").trim(),
        phone: formData.get("phone").trim(),
        shippingAddress: formData.get("shippingAddress").trim(),
        deliveryNote: formData.get("deliveryNote").trim(),
        paymentMethod
      })
    });
    state.cart = [];
    persistCart();
    byId("checkout-dialog").close();
    form.reset();
    byId("recipient-name").value = state.user.fullName;
    await loadCatalog();
    if (paymentMethod === "VIETQR_TRANSFER" && order.vietQr) {
      showQrModal(order.id, order.vietQr);
      toast(`Đã tạo đơn #${order.id}. Vui lòng quét mã VietQR để hoàn tất chuyển khoản.`);
    } else {
      toast(paymentMethod === "CASH_ON_DELIVERY"
        ? `Đã đặt đơn #${order.id} thành công (COD).`
        : `Đã đặt đơn #${order.id} thành công.`);
    }
  } catch (error) {
    toast(error.message, true);
  } finally {
    button.disabled = false;
  }
}

function paymentMethodLabel(method) {
  if (method === "CASH_ON_DELIVERY") return "Thanh toán khi nhận hàng (COD)";
  if (method === "VIETQR_TRANSFER") return "Chuyển khoản ngân hàng (VietQR 24/7)";
  if (method === "ONLINE_SIMULATED") return "Thanh toán trực tuyến (mô phỏng)";
  return "Chưa có thông tin";
}

function orderStatusLabel(status) {
  const map = {
    CONFIRMED: "Đã xác nhận · COD",
    AWAITING_PAYMENT: "Chờ chuyển khoản QR",
    PAID: "Đã thanh toán",
    SHIPPING: "Đang giao hàng",
    DELIVERED: "Giao thành công",
    CANCELLED: "Đã hủy",
    PAYMENT_FAILED: "Thanh toán thất bại",
    PENDING: "Đang xử lý"
  };
  return map[status] || status;
}

const ORDER_FILTERS = [
  { key: "ALL", label: "Tất cả" },
  { key: "AWAITING_PAYMENT", label: "Chờ chuyển khoản" },
  { key: "ACTIVE", label: "Đã xác nhận / Thanh toán" },
  { key: "CANCELLED", label: "Đã hủy" }
];

function filterOrders(orders, filterKey) {
  if (filterKey === "ALL") return orders;
  if (filterKey === "ACTIVE") return orders.filter((o) => o.status === "CONFIRMED" || o.status === "PAID");
  return orders.filter((o) => o.status === filterKey);
}

function renderOrderFilters() {
  byId("customer-order-filters").innerHTML = ORDER_FILTERS.map((f) =>
    `<button type="button" class="order-filter-chip ${state.customerOrderFilter === f.key ? "active" : ""}" data-customer-order-filter="${f.key}">${f.label}</button>`
  ).join("");
}

function orderCard(order) {
  const lines = order.items.map((item) =>
    `${escapeHtml(item.productName)} × ${item.quantity} (${money(item.unitPrice)})`
  ).join(" · ");
  const date = new Intl.DateTimeFormat("vi-VN", { dateStyle: "medium", timeStyle: "short" })
    .format(new Date(order.createdAt));
  const shipping = order.shippingAddress
    ? `<br>Người nhận: <strong>${escapeHtml(order.recipientName)}</strong> · ${escapeHtml(order.phone)}<br>Địa chỉ: ${escapeHtml(order.shippingAddress)}`
    : "";
  const note = order.deliveryNote ? `<br>Ghi chú: ${escapeHtml(order.deliveryNote)}` : "";
  const awaitingQr = order.status === "AWAITING_PAYMENT" && order.paymentMethod === "VIETQR_TRANSFER";
  const canCancel = order.status === "CONFIRMED" || order.status === "AWAITING_PAYMENT" || order.status === "PAID";
  const btns = [];
  if (awaitingQr) {
    btns.push(`<button type="button" class="order-action-btn primary" data-open-qr="${order.id}">Quét mã QR thanh toán</button>`);
  }
  if (canCancel) {
    btns.push(`<button type="button" class="order-action-btn danger" data-cancel-order="${order.id}">Hủy đơn hàng</button>`);
  }
  const actions = btns.length ? `<div class="order-actions">${btns.join("")}</div>` : "";

  const subtotalText = money(order.subtotal ?? order.total);
  const shipFee = Number(order.shippingFee ?? 0);
  const shipText = shipFee === 0 ? "Miễn phí" : money(shipFee);

  return `<article class="order-card">
    <div class="order-head">
      <strong>Đơn hàng #${order.id} · ${money(order.total)}</strong>
      <span class="order-status status-${escapeHtml(order.status)}">${escapeHtml(orderStatusLabel(order.status))}</span>
    </div>
    <p class="order-meta">
      ${lines}<br>
      ${date}<br>
      ${paymentMethodLabel(order.paymentMethod)}${shipping}${note}
    </p>
    <div class="order-breakdown">
      <span>Tạm tính: ${subtotalText}</span>
      <span>Phí giao: ${shipText}</span>
      <span>Tổng: <strong>${money(order.total)}</strong></span>
    </div>
    ${actions}
  </article>`;
}

function renderOrderList() {
  const target = byId("orders-list");
  renderOrderFilters();
  const filtered = filterOrders(state.customerOrders, state.customerOrderFilter);
  target.innerHTML = filtered.length
    ? filtered.map(orderCard).join("")
    : '<div class="cart-empty">Không có đơn hàng nào ở trạng thái này.</div>';
}

async function openOrders() {
  const dialog = byId("orders-dialog");
  const target = byId("orders-list");
  target.innerHTML = '<div class="loading-card">Đang tải đơn hàng...</div>';
  if (!dialog.open) dialog.showModal();
  try {
    state.customerOrders = await request("/api/orders/mine");
    renderOrderList();
  } catch (error) {
    target.innerHTML = `<div class="cart-empty">${escapeHtml(error.message)}</div>`;
  }
}

// Backdrop click to close dialogs
document.querySelectorAll("dialog").forEach((dialog) => {
  dialog.addEventListener("click", (event) => {
    if (event.target === dialog) dialog.close();
  });
});

// Delegated clicks
document.addEventListener("click", async (event) => {
  const detailTrigger = event.target.closest("[data-detail]");
  if (detailTrigger) {
    await openProductDetail(detailTrigger.dataset.detail);
    return;
  }
  if (event.target.id === "detail-qty-minus" && state.detailProduct) {
    if (state.detailQty > 1) {
      state.detailQty -= 1;
      byId("detail-qty-val").textContent = String(state.detailQty);
    }
    return;
  }
  if (event.target.id === "detail-qty-plus" && state.detailProduct) {
    const inCart = state.cart.find((item) => item.product.id === state.detailProduct.id)?.quantity || 0;
    const maxAddable = Math.max(0, state.detailProduct.stock - inCart);
    if (state.detailQty < maxAddable) {
      state.detailQty += 1;
      byId("detail-qty-val").textContent = String(state.detailQty);
    }
    return;
  }
  if (event.target.id === "detail-add-cart" && state.detailProduct && state.detailQty > 0) {
    if (addToCart(state.detailProduct.id, state.detailQty, state.detailProduct)) {
      byId("product-detail-dialog").close();
    }
    return;
  }
  if (event.target.id === "detail-buy-now" && state.detailProduct && state.detailQty > 0) {
    if (addToCart(state.detailProduct.id, state.detailQty, state.detailProduct)) {
      byId("product-detail-dialog").close();
      openCheckout();
    }
    return;
  }

  const category = event.target.closest("[data-category]");
  if (category) {
    state.category = category.dataset.category;
    await loadCatalog();
    return;
  }
  const add = event.target.closest("[data-add]");
  if (add) {
    addToCart(add.dataset.add);
    return;
  }
  const remove = event.target.closest("[data-remove]");
  if (remove) {
    state.cart = state.cart.filter((item) => item.product.id !== Number(remove.dataset.remove));
    persistCart();
    renderProducts();
    return;
  }
  const quantity = event.target.closest("[data-quantity]");
  if (quantity) {
    const item = state.cart.find((entry) => entry.product.id === Number(quantity.dataset.quantity));
    if (!item) return;
    item.quantity += Number(quantity.dataset.change);
    if (item.quantity <= 0) state.cart = state.cart.filter((entry) => entry !== item);
    persistCart();
    renderProducts();
    return;
  }
  const customerFilter = event.target.closest("[data-customer-order-filter]");
  if (customerFilter) {
    state.customerOrderFilter = customerFilter.dataset.customerOrderFilter;
    renderOrderList();
    return;
  }
  const openQrBtn = event.target.closest("[data-open-qr]");
  if (openQrBtn) {
    await openOrderQr(openQrBtn.dataset.openQr);
    return;
  }
  const copyBtn = event.target.closest("[data-copy-target]");
  if (copyBtn) {
    const text = byId(copyBtn.dataset.copyTarget)?.textContent?.trim() || "";
    if (text && navigator.clipboard) {
      await navigator.clipboard.writeText(text);
      toast(`Đã sao chép: ${text}`);
    }
    return;
  }
  if (event.target.id === "qr-copy-amount" && state.activeQrAmountRaw) {
    if (navigator.clipboard) {
      await navigator.clipboard.writeText(String(state.activeQrAmountRaw));
      toast(`Đã sao chép số tiền: ${state.activeQrAmountRaw}`);
    }
    return;
  }
  if (event.target.id === "qr-confirm-btn") {
    await confirmQrPayment();
    return;
  }
  const cancelOrderBtn = event.target.closest("[data-cancel-order]");
  if (cancelOrderBtn && window.confirm(`Bạn có chắc muốn hủy đơn hàng #${cancelOrderBtn.dataset.cancelOrder}?`)) {
    try {
      await request(`/api/orders/${cancelOrderBtn.dataset.cancelOrder}/cancel`, { method: "POST" });
      toast(`Đã hủy đơn hàng #${cancelOrderBtn.dataset.cancelOrder} và hoàn tồn kho.`);
      await Promise.all([openOrders(), loadCatalog()]);
    } catch (error) {
      toast(error.message, true);
    }
    return;
  }
  const close = event.target.closest("[data-close]");
  if (close) byId(close.dataset.close).close();
});

// Keyboard accessibility
document.addEventListener("keydown", (event) => {
  if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === "k") {
    event.preventDefault();
    byId("search-input").focus();
  }
  if (event.key === "Enter" && event.target.matches("[data-detail]")) {
    openProductDetail(event.target.dataset.detail);
  }
});

// Hero controls
byId("hero-prev").addEventListener("click", () => stepHero(-1));
byId("hero-next").addEventListener("click", () => stepHero(1));
byId("hero-featured-btn").addEventListener("click", () => {
  const first = state.products[0] || state.allProductsCache[0];
  if (first) openProductDetail(first.id);
});

// Search, Sort & Filter controls
byId("search-input").addEventListener("input", (event) => {
  state.query = event.target.value.trim();
  window.clearTimeout(byId("search-input").searchTimer);
  byId("search-input").searchTimer = window.setTimeout(loadCatalog, 220);
});
byId("sort-select").addEventListener("change", (event) => {
  state.sort = event.target.value;
  loadCatalog();
});
byId("in-stock-toggle").addEventListener("change", (event) => {
  state.inStockOnly = event.target.checked;
  loadCatalog();
});
function resetFilters() {
  state.category = "";
  state.query = "";
  state.sort = "";
  state.inStockOnly = false;
  byId("search-input").value = "";
  byId("sort-select").value = "";
  byId("in-stock-toggle").checked = false;
  loadCatalog();
}
byId("clear-filters").addEventListener("click", resetFilters);
byId("empty-reset").addEventListener("click", resetFilters);

// Navigation & Modals
byId("account-open").addEventListener("click", openAccountDialog);
byId("cart-open").addEventListener("click", () => byId("cart-dialog").showModal());
byId("checkout-button").addEventListener("click", openCheckout);
byId("checkout-form").addEventListener("submit", checkout);
byId("checkout-back").addEventListener("click", () => {
  byId("checkout-dialog").close();
  byId("cart-dialog").showModal();
});
byId("account-orders-btn").addEventListener("click", () => {
  byId("account-dialog").close();
  openOrders();
});
byId("account-logout-btn").addEventListener("click", () => {
  byId("account-dialog").close();
  clearSession();
  toast("Bạn đã đăng xuất.");
});

// Preload hero slide images
HERO_SLIDES.forEach((slide) => {
  const img = new Image();
  img.src = slide.image;
});

// Stats count-up on scroll
function initStatsCounter() {
  const section = byId("stats");
  if (!section) return;
  const counters = Array.from(section.querySelectorAll(".stat-value"));
  const formatStat = (value, decimals, suffix) => {
    const formatted = decimals > 0
      ? value.toFixed(decimals)
      : new Intl.NumberFormat("vi-VN").format(Math.round(value));
    return `${formatted}${suffix}`;
  };
  const runAnimation = () => {
    section.classList.add("is-visible");
    const reducedMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    counters.forEach((el) => {
      const target = Number(el.dataset.target || 0);
      const decimals = Number(el.dataset.decimals || 0);
      const suffix = el.dataset.suffix || "";
      if (reducedMotion) {
        el.textContent = formatStat(target, decimals, suffix);
        return;
      }
      const duration = 1400;
      const start = performance.now();
      const step = (now) => {
        const progress = Math.min(1, (now - start) / duration);
        const eased = 1 - Math.pow(1 - progress, 3);
        el.textContent = formatStat(target * eased, decimals, suffix);
        if (progress < 1) {
          requestAnimationFrame(step);
        } else {
          el.textContent = formatStat(target, decimals, suffix);
        }
      };
      requestAnimationFrame(step);
    });
  };
  if ("IntersectionObserver" in window) {
    const observer = new IntersectionObserver((entries) => {
      if (entries.some((entry) => entry.isIntersecting)) {
        runAnimation();
        observer.disconnect();
      }
    }, { threshold: 0.25 });
    observer.observe(section);
  } else {
    runAnimation();
  }
}

// Init
renderHero();
resetHeroTimer();
renderAccount();
renderCart();
initStatsCounter();
loadAuthConfig();
loadCatalog();
