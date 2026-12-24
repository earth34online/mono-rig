(function() {
  function normalizeUrl(u) {
    if (!u) return "";
    var s = String(u).trim();
    if (s.indexOf("//") === 0) return "https:" + s;
    if (s.indexOf("http://") === 0) return s.replace("http://", "https://");
    return s;
  }

  function detectVerification() {
    var href = (window.location && window.location.href) ? window.location.href.toLowerCase() : "";
    var authHints = ["plogin.m.jd.com", "passport.jd.com", "cfe.m.jd.com", "aq.jd.com", "risk", "captcha", "verify", "/user/login"];
    for (var i = 0; i < authHints.length; i++) {
      if (href.indexOf(authHints[i]) !== -1) {
        return { needed: true, reason: "需要京东登录或安全验证" };
      }
    }
    var bodyText = (document.body && document.body.innerText) ? document.body.innerText : "";
    if (bodyText.indexOf("安全验证") !== -1 || bodyText.indexOf("拖动滑块") !== -1 || bodyText.indexOf("请先登录") !== -1 || bodyText.indexOf("京东登录注册") !== -1) {
      return { needed: true, reason: "京东触发安全校验或登录确认" };
    }
    if (document.querySelector("#captcha, .jcap, [class*='captcha'], [class*='verify-wrap'], input[type='password']")) {
      return { needed: true, reason: "检测到验证组件" };
    }
    return { needed: false, reason: "" };
  }

  function parsePriceCents(text) {
    if (!text) return 0;
    var m = String(text).replace(/,/g, "").match(/(\d+(?:\.\d{1,2})?)/);
    if (!m) return 0;
    var val = parseFloat(m[1]);
    if (isNaN(val) || val <= 0) return 0;
    return Math.round(val * 100);
  }

  function parseCommentCount(text) {
    if (!text) return null;
    var s = String(text).replace(/,/g, "");
    var wan = s.match(/(\d+(?:\.\d+)?)\s*万\+?\s*(?:条)?评价/);
    if (wan) return Math.round(parseFloat(wan[1]) * 10000);
    var num = s.match(/(\d+)\+?\s*(?:条)?评价/);
    if (num) return parseInt(num[1], 10);
    var genericWan = s.match(/(\d+(?:\.\d+)?)\s*万\+/);
    if (genericWan) return Math.round(parseFloat(genericWan[1]) * 10000);
    return null;
  }

  function parseGoodRate(text) {
    if (!text) return null;
    var m = String(text).match(/(\d{2,3}(?:\.\d+)?)\s*%\s*好评/);
    if (!m) m = String(text).match(/好评率?\s*(\d{2,3}(?:\.\d+)?)\s*%/);
    if (!m) return null;
    var v = parseFloat(m[1]);
    return (v >= 0 && v <= 100) ? v : null;
  }

  function extractSkuFromElement(el) {
    var attrs = ["data-sku", "skuid", "wareid", "data-wareid", "data-sku-id", "data-id"];
    for (var i = 0; i < attrs.length; i++) {
      var v = el.getAttribute && el.getAttribute(attrs[i]);
      if (v && /^\d{5,20}$/.test(v.trim())) return v.trim();
    }
    var links = el.querySelectorAll ? el.querySelectorAll("a[href]") : [];
    for (var j = 0; j < links.length; j++) {
      var href = links[j].getAttribute("href") || "";
      var m = href.match(/(?:product\/|sku=|\/)(\d{6,16})(?:\.html|&|$|\?)/);
      if (m) return m[1];
    }
    var html = el.innerHTML || "";
    var hm = html.match(/(?:skuid|sku|wareId|product\/)["'=:\/\\s]*(\d{7,16})/i);
    return hm ? hm[1] : "";
  }

  function extractImageFromElement(el) {
    var imgs = el.querySelectorAll ? el.querySelectorAll("img") : [];
    for (var i = 0; i < imgs.length; i++) {
      var img = imgs[i];
      var src = img.getAttribute("data-src") || img.getAttribute("data-lazy-img") || img.getAttribute("src") || "";
      if (!src) continue;
      if (src.indexOf("data:image") === 0) continue;
      if (/icon|badge|logo|self|zy|tag|plus/i.test(src) && (img.width > 0 && img.width < 48)) continue;
      if (src.indexOf("360buyimg.com") !== -1 || src.indexOf("jd.com") !== -1 || src.indexOf("http") === 0 || src.indexOf("//") === 0) {
        return normalizeUrl(src);
      }
    }
    return "";
  }

  window.__monoRigParseSearch = function() {
    var check = detectVerification();
    if (check.needed) {
      return JSON.stringify({ status: "NEEDS_VERIFICATION", reason: check.reason, url: window.location.href, items: [] });
    }

    var selectors = [
      "[skuid]",
      "[data-sku]",
      "[wareid]",
      ".search_prolist_item",
      ".gl-item",
      "[class*='pro_item']",
      "[class*='goods_item']",
      "[class*='product_item']",
      "[class*='search_item']"
    ];

    var nodes = [];
    for (var s = 0; s < selectors.length; s++) {
      var found = document.querySelectorAll(selectors[s]);
      if (found && found.length >= 2) {
        nodes = Array.prototype.slice.call(found);
        break;
      }
    }

    var seen = {};
    var items = [];
    for (var i = 0; i < nodes.length && items.length < 40; i++) {
      var el = nodes[i];
      var fullText = (el.innerText || "").replace(/\s+/g, " ").trim();
      if (fullText.length < 8) continue;

      var skuId = extractSkuFromElement(el);
      var priceEl = el.querySelector("[class*='price'], .p-price, .search_prolist_price, strong[data-price]");
      var priceCents = parsePriceCents(priceEl ? priceEl.innerText : "");
      if (priceCents <= 0) {
        var pm = fullText.match(/[¥￥]\s*(\d+(?:\.\d{1,2})?)/);
        if (pm) priceCents = parsePriceCents(pm[1]);
      }
      if (priceCents <= 0) continue;

      var titleEl = el.querySelector("[class*='title'], .p-name em, .p-name, .search_prolist_title, [class*='name']");
      var title = titleEl ? (titleEl.innerText || "").replace(/\s+/g, " ").trim() : "";
      if (title.length < 4) {
        var parts = fullText.split(/[¥￥]/);
        title = (parts[0] || fullText).trim().slice(0, 120);
      }
      if (!title) continue;

      var key = skuId || (title.slice(0, 40) + "_" + priceCents);
      if (seen[key]) continue;
      seen[key] = true;

      var shopEl = el.querySelector("[class*='shop'], .p-shop, [class*='store']");
      var shopName = shopEl ? (shopEl.innerText || "").replace(/\s+/g, " ").trim() : "";
      if (!shopName) {
        var sm = fullText.match(/([\u4e00-\u9fa5A-Za-z0-9\-]+(?:自营旗舰店|官方旗舰店|旗舰店|专卖店|专营店|京东自营))/);
        if (sm) shopName = sm[1];
      }
      shopName = shopName.replace(/进店\s*>?/g, "").trim();

      var isSelf = false;
      if (shopName.indexOf("自营") !== -1 || fullText.indexOf("京东自营") !== -1) {
        isSelf = true;
      } else {
        var selfBadge = el.querySelector("[class*='self'], [class*='zy'], img[src*='self'], img[src*='zy'], .icon_zy");
        if (selfBadge) isSelf = true;
        var tags = el.querySelectorAll("i, span, em");
        for (var t = 0; t < tags.length; t++) {
          if ((tags[t].innerText || "").trim() === "自营") {
            isSelf = true;
            break;
          }
        }
      }

      var imageUrl = extractImageFromElement(el);
      var commentCount = parseCommentCount(fullText);
      var goodRate = parseGoodRate(fullText);
      var productUrl = skuId ? ("https://item.m.jd.com/product/" + skuId + ".html") : "";

      items.push({
        skuId: skuId || ("tmp_" + i),
        title: title,
        priceCents: priceCents,
        imageUrl: imageUrl,
        shopName: shopName || (isSelf ? "京东自营" : "京东店铺"),
        isSelfOperated: isSelf,
        goodRatePercent: goodRate,
        commentCount: commentCount,
        productUrl: productUrl
      });
    }

    if (items.length === 0) {
      return JSON.stringify({ status: "LOADING", reason: "等待商品列表渲染", url: window.location.href, items: [] });
    }
    return JSON.stringify({ status: "OK", reason: "", url: window.location.href, items: items });
  };

  window.__monoRigParseDetail = function() {
    var check = detectVerification();
    if (check.needed) {
      return JSON.stringify({ status: "NEEDS_VERIFICATION", reason: check.reason, url: window.location.href });
    }
    var fullText = (document.body && document.body.innerText) ? document.body.innerText : "";
    var priceEl = document.querySelector("#priceSale, .price, [class*='price_num'], [class*='p_price'], [class*='realPrice']");
    var priceCents = parsePriceCents(priceEl ? priceEl.innerText : "");
    if (priceCents <= 0) {
      var pm = fullText.match(/[¥￥]\s*(\d+(?:\.\d{1,2})?)/);
      if (pm) priceCents = parsePriceCents(pm[1]);
    }
    var titleEl = document.querySelector("#itemName, .fn_text_wrap, [class*='item_name'], h1");
    var title = titleEl ? (titleEl.innerText || "").replace(/\s+/g, " ").trim() : (document.title || "");
    var shopEl = document.querySelector("#shopName, [class*='shop_name'], [class*='store_name']");
    var shopName = shopEl ? (shopEl.innerText || "").replace(/\s+/g, " ").trim() : "";
    var isSelf = shopName.indexOf("自营") !== -1 || fullText.indexOf("京东自营") !== -1;
    var imageUrl = extractImageFromElement(document);
    var goodRate = parseGoodRate(fullText);
    var commentCount = parseCommentCount(fullText);
    if (priceCents <= 0) {
      return JSON.stringify({ status: "LOADING", reason: "等待价格渲染", url: window.location.href });
    }
    return JSON.stringify({
      status: "OK",
      title: title,
      priceCents: priceCents,
      imageUrl: imageUrl,
      shopName: shopName || (isSelf ? "京东自营" : ""),
      isSelfOperated: isSelf,
      goodRatePercent: goodRate,
      commentCount: commentCount,
      url: window.location.href
    });
  };
})();
