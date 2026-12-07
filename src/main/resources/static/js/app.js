(() => {
  const API = "/api/v1";
  const tokenKey = "nearby-circle-token";
  const state = {
    token: localStorage.getItem(tokenKey),
    user: null,
    categories: [],
    activeCategory: null,
    activeView: "discover",
    feedMode: "hot",
    feedPage: 1,
    nearbyPage: 1,
    longitude: 120.1551,
    latitude: 30.2741,
    useAmapPlaces: false,
    amap: null,
    locationMap: null,
    locationMarker: null,
    locationCandidates: [],
    pendingLocation: null,
    amapPlaces: [],
    selectedPlace: null,
    places: [],
    followStates: new Map()
  };
  const $ = (selector) => document.querySelector(selector);
  const escapeHtml = (value = "") => String(value).replace(/[&<>"']/g, (char) => ({
    "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;"
  })[char]);

  async function request(path, options = {}) {
    const headers = new Headers(options.headers || {});
    if (state.token) headers.set("authorization", state.token);
    if (options.body && !(options.body instanceof FormData)) headers.set("Content-Type", "application/json");
    const response = await fetch(path, { ...options, headers });
    if (response.status === 401) {
      state.token = null;
      state.user = null;
      state.followStates.clear();
      localStorage.removeItem(tokenKey);
      updateAccount();
      throw new Error("登录状态已失效，请重新登录");
    }
    const result = await response.json();
    if (!response.ok || result.success === false) throw new Error(result.errorMsg || "请求失败，请稍后再试");
    return result;
  }

  function notify(message) {
    const toast = $("#toast");
    toast.textContent = message;
    toast.classList.add("is-visible");
    clearTimeout(notify.timer);
    notify.timer = setTimeout(() => toast.classList.remove("is-visible"), 2800);
  }

  function reverseGeocode(AMap, position) {
    const geocoder = new AMap.Geocoder({ radius: 1000, extensions: "all" });
    return new Promise((resolve) => {
      geocoder.getAddress(position, (status, result) => {
        if (status !== "complete" || result?.info !== "OK") {
          resolve(null);
          return;
        }
        const address = result.regeocode?.addressComponent;
        const shortAddress = [
          address?.city || address?.province,
          address?.district,
          address?.township
        ].filter(Boolean).filter((part, index, parts) => parts.indexOf(part) === index).join(" ");
        resolve({
          short: shortAddress || result.regeocode?.formattedAddress || null,
          full: result.regeocode?.formattedAddress || shortAddress || null
        });
      });
    });
  }

  async function loadAmapSdk() {
    if (state.amap) return state.amap;
    const apiKey = window.AMAP_WEB_KEY;
    const securityJsCode = window.AMAP_SECURITY_JS_CODE;
    if (!apiKey || !securityJsCode || !window.AMapLoader) {
      throw new Error("高德地图配置未加载，请检查本机配置");
    }
    state.amap = await window.AMapLoader.load({
      key: apiKey,
      version: "2.0",
      plugins: ["AMap.Geolocation", "AMap.Geocoder", "AMap.PlaceSearch"]
    });
    return state.amap;
  }

  function setPickerSelection(location, label) {
    if (!location || !Number.isFinite(location.longitude) || !Number.isFinite(location.latitude)) return;
    state.pendingLocation = location;
    $("#location-picker-selection").textContent = label || `${location.latitude.toFixed(5)}, ${location.longitude.toFixed(5)}`;
    $("#confirm-location").disabled = false;
    if (state.locationMarker) {
      state.locationMarker.setPosition([location.longitude, location.latitude]);
      state.locationMap?.setCenter([location.longitude, location.latitude]);
    }
  }

  async function locationLabel(AMap, position) {
    const address = await reverseGeocode(AMap, position);
    return address?.short || `${position.getLat().toFixed(5)}, ${position.getLng().toFixed(5)}`;
  }

  async function getDeviceLocation(AMap) {
    const geolocation = new AMap.Geolocation({
      enableHighAccuracy: true,
      timeout: 10000,
      maximumAge: 0,
      convert: true
    });
    return new Promise((resolve, reject) => {
      geolocation.getCurrentPosition((status, position) => {
        if (status === "complete" && position?.position) resolve(position.position);
        else reject(position);
      });
    });
  }

  async function applyLocation(location, label, source) {
    state.longitude = location.longitude;
    state.latitude = location.latitude;
    state.useAmapPlaces = true;
    state.nearbyPage = 1;
    const locationButton = $("#location-button");
    const locationText = label || (source === "current" ? "当前位置" : "已选位置");
    locationButton.querySelector("span").textContent = locationText;
    locationButton.title = label;
    locationButton.setAttribute("aria-label", `${locationText}：${label}`);
    await loadPlaces();
    notify(`已切换到${label}，附近地点已更新`);
  }

  async function openLocationPicker() {
    const dialog = $("#location-picker-modal");
    dialog.showModal();
    $("#location-search-input").value = "";
    $("#location-picker-results").innerHTML = "<span>搜索结果会显示在这里</span>";
    $("#confirm-location").disabled = true;
    $("#location-picker-selection").textContent = "请搜索地点或在地图上选择位置";
    state.pendingLocation = null;
    try {
      const AMap = await loadAmapSdk();
      if (!state.locationMap) {
        state.locationMap = new AMap.Map("location-picker-map", {
          zoom: 13,
          center: [state.longitude, state.latitude],
          resizeEnable: true
        });
        state.locationMarker = new AMap.Marker({ position: [state.longitude, state.latitude] });
        state.locationMap.add(state.locationMarker);
        state.locationMap.on("click", async (event) => {
          const position = event.lnglat;
          const location = { longitude: position.getLng(), latitude: position.getLat() };
          setPickerSelection(location, "正在识别所选位置…");
          $("#confirm-location").disabled = true;
          const label = await locationLabel(AMap, position);
          if (state.pendingLocation === location) {
            $("#location-picker-selection").textContent = label;
            $("#confirm-location").disabled = false;
          }
        });
      }
      setTimeout(() => state.locationMap?.resize(), 80);
    } catch (error) {
      $("#location-picker-results").innerHTML = `<span>${escapeHtml(error.message)}</span>`;
      notify(error.message);
    }
  }

  async function searchPickerLocations(query) {
    const results = $("#location-picker-results");
    const keyword = query.trim();
    if (!keyword) {
      results.innerHTML = "<span>先输入地址或地点名称</span>";
      return;
    }
    results.innerHTML = "<span>正在搜索地点…</span>";
    try {
      const AMap = await loadAmapSdk();
      const placeSearch = new AMap.PlaceSearch({ pageSize: 8, pageIndex: 1, extensions: "all" });
      placeSearch.search(keyword, (status, result) => {
        const candidates = status === "complete" ? result?.poiList?.pois || [] : [];
        state.locationCandidates = candidates;
        if (!candidates.length) {
          results.innerHTML = "<span>没有找到相关地点，试试更具体的地址</span>";
          return;
        }
        results.innerHTML = candidates.map((place, index) => `
          <button type="button" class="location-result" data-location-candidate="${index}">
            <strong>${escapeHtml(place.name || "未命名地点")}</strong>
            <span>${escapeHtml([place.cityname, place.adname, place.address].filter(Boolean).join(" · ") || place.type || "")}</span>
          </button>`).join("");
      });
    } catch (error) {
      results.innerHTML = `<span>${escapeHtml(error.message || "地点搜索失败，请稍后重试")}</span>`;
    }
  }

  async function choosePickerCandidate(index) {
    const place = state.locationCandidates[index];
    if (!place?.location) return;
    const longitude = typeof place.location.getLng === "function" ? place.location.getLng() : Number(place.location.lng);
    const latitude = typeof place.location.getLat === "function" ? place.location.getLat() : Number(place.location.lat);
    if (!Number.isFinite(longitude) || !Number.isFinite(latitude)) {
      notify("这个搜索结果没有可用坐标，请在地图上重新选择");
      return;
    }
    const location = { longitude, latitude };
    document.querySelectorAll(".location-result").forEach((button) => {
      button.classList.toggle("is-selected", Number(button.dataset.locationCandidate) === index);
    });
    state.locationMap?.setZoomAndCenter(15, [longitude, latitude]);
    setPickerSelection(location, [place.name, place.cityname, place.adname, place.address].filter(Boolean).join(" · "));
  }

  async function useCurrentLocationInPicker() {
    const button = $("#picker-current-location");
    button.disabled = true;
    try {
      const AMap = await loadAmapSdk();
      const position = await getDeviceLocation(AMap);
      const location = { longitude: position.getLng(), latitude: position.getLat() };
      const label = await locationLabel(AMap, position);
      state.locationMap?.setZoomAndCenter(15, [location.longitude, location.latitude]);
      setPickerSelection(location, label);
    } catch (error) {
      notify(error?.message || error?.info || "获取当前位置失败，请检查浏览器的位置权限");
    } finally {
      button.disabled = false;
    }
  }

  function updateAccount() {
    const button = $("#account-button");
    button.textContent = state.user?.nickName?.slice(0, 1) || "入";
    button.setAttribute("aria-label", state.user ? `已登录，${state.user.nickName || "用户"}` : "登录");
    button.title = state.user ? `${state.user.nickName || "已登录"} · 点击退出` : "登录";
  }

  async function loadMe() {
    if (!state.token) return;
    try {
      const result = await request(`${API}/users/me`);
      state.user = result.data;
    } catch {
      state.user = null;
    }
    updateAccount();
  }

  async function loadCategories() {
    const container = $("#category-list");
    try {
      const result = await request(`${API}/place-categories/list`);
      state.categories = Array.isArray(result.data) ? result.data : [];
      if (!state.categories.length) {
        container.innerHTML = '<p class="loading-inline">暂无分类</p>';
        return;
      }
      const icons = ["⌂", "◒", "✿", "▱", "⌁", "◉", "✳", "⌘"];
      container.innerHTML = `
        <button class="category-item ${state.activeCategory === null ? "is-selected" : ""}" data-category="all">
          <span class="category-icon icon-all">✳</span><span>为你推荐</span>
        </button>
        ${state.categories.map((category, index) => `
          <button class="category-item ${Number(state.activeCategory) === Number(category.id) ? "is-selected" : ""}" data-category="${escapeHtml(category.id)}">
            <span class="category-icon">${icons[index % icons.length]}</span><span>${escapeHtml(category.name)}</span>
          </button>
        `).join("")}`;
    } catch (error) {
      container.innerHTML = '<p class="loading-inline">分类暂时无法加载</p>';
      notify(error.message);
    }
  }

  async function loadPlaces({ search = null } = {}) {
    const list = $("#nearby-list");
    list.innerHTML = '<div class="loading-inline">正在找附近的好去处</div>';
    try {
      if (search === null && state.useAmapPlaces && state.amap) {
        const pois = await searchAmapPlaces(state.amap);
        renderAmapPlaces(pois);
        return;
      }

      let result;
      if (search !== null) {
        const params = new URLSearchParams({ name: search, current: "1" });
        result = await request(`${API}/places/of/name?${params}`);
      } else if (state.activeCategory || state.useAmapPlaces) {
        const params = new URLSearchParams({
          categoryId: String(state.activeCategory || state.categories[0]?.id || 1),
          longitude: String(state.longitude),
          latitude: String(state.latitude),
          current: String(state.nearbyPage)
        });
        result = await request(`${API}/places/nearby?${params}`);
      } else {
        const params = new URLSearchParams({ typeId: "1", current: String(state.nearbyPage) });
        result = await request(`${API}/places/of/type?${params}`);
      }
      state.places = Array.isArray(result.data) ? result.data : [];
      renderPlaces(state.places);
    } catch (error) {
      list.innerHTML = `<div class="loading-inline">${escapeHtml(error.message)}</div>`;
    }
  }

  function nearbyKeywords() {
    const category = state.categories.find((item) => Number(item.id) === Number(state.activeCategory));
    const name = category?.name || "";
    if (!name || name === "为你推荐") return ["餐饮", "购物", "生活服务"];
    if (/美食|餐饮|咖啡|茶饮|小吃/.test(name)) return ["餐饮"];
    if (/ktv|KTV|唱歌/i.test(name)) return ["KTV"];
    if (/丽人|美发|理发/.test(name)) return ["美容美发"];
    if (/美睫|美甲/.test(name)) return ["美甲"];
    if (/按摩|足疗/.test(name)) return ["按摩 足疗"];
    if (/SPA|美容/.test(name)) return ["美容 SPA"];
    if (/亲子|游乐|儿童/.test(name)) return ["亲子乐园"];
    if (/酒吧/.test(name)) return ["酒吧"];
    if (/轰趴/.test(name)) return ["轰趴馆"];
    if (/健身|运动/.test(name)) return ["健身房"];
    return [name];
  }

  function searchAmapKeyword(AMap, keyword) {
    const placeSearch = new AMap.PlaceSearch({
      pageSize: 10,
      pageIndex: 1,
      extensions: "all"
    });
    return new Promise((resolve, reject) => {
      placeSearch.searchNearBy(
        keyword,
        [state.longitude, state.latitude],
        5000,
        (status, result) => {
          if (status !== "complete") {
            reject(new Error(result?.info || "高德附近搜索失败"));
            return;
          }
          resolve(result?.poiList?.pois || []);
        }
      );
    });
  }

  async function searchAmapPlaces(AMap) {
    const results = await Promise.all(nearbyKeywords().map((keyword) => searchAmapKeyword(AMap, keyword)));
    const unique = new Map();
    results.flat().forEach((poi) => {
      if (poi.id && !unique.has(poi.id)) unique.set(poi.id, poi);
    });
    return [...unique.values()]
      .sort((first, second) => (first.distance ?? Infinity) - (second.distance ?? Infinity))
      .slice(0, 5);
  }

  function renderAmapPlaces(pois) {
    const list = $("#nearby-list");
    if (!pois.length) {
      list.innerHTML = '<div class="loading-inline">当前位置附近暂时没有找到该类地点</div>';
      return;
    }
    state.amapPlaces = pois;
    list.innerHTML = pois.map((poi) => {
      const location = poi.location;
      const address = [poi.adname, poi.address].filter(Boolean).join(" ");
      const distance = Number.isFinite(Number(poi.distance))
        ? `${Number(poi.distance) < 1000 ? Math.round(Number(poi.distance)) + "m" : (Number(poi.distance) / 1000).toFixed(1) + "km"}`
        : "附近";
      const rating = poi.biz_ext?.rating ? `★ ${escapeHtml(poi.biz_ext.rating)}` : "高德地图";
      const mapUrl = location
        ? `https://uri.amap.com/marker?position=${encodeURIComponent(`${location.lng},${location.lat}`)}&name=${encodeURIComponent(poi.name || "")}&src=nearby-circle&coordinate=gaode&callnative=0`
        : "";
      return `<article class="place-card place-card-amap">
        <div class="place-thumb"><div class="place-thumb-placeholder">⌖</div></div>
        <div class="place-details">
          <h3>${escapeHtml(poi.name || "附近地点")}</h3>
          <p>${escapeHtml(address || poi.type || "地址信息暂缺")}</p>
          <div class="place-rating">
            <span>${rating}</span><span>· ${escapeHtml(distance)}</span>
            ${mapUrl ? `<a class="place-map-link" href="${mapUrl}" target="_blank" rel="noopener noreferrer">导航</a>` : ""}
          </div>
          <button type="button" class="place-associate-link" data-amap-place="${escapeHtml(poi.id)}">写动态</button>
        </div>
      </article>`;
    }).join("");
  }

  function renderPlaces(places) {
    const list = $("#nearby-list");
    if (!places.length) {
      list.innerHTML = '<div class="loading-inline">附近暂时没有找到地点</div>';
      return;
    }
    list.innerHTML = places.slice(0, 5).map((place) => {
      const image = place.coverImage || (place.images ? place.images.split(",")[0] : "");
      const score = place.score == null ? "新发现" : Number(place.score).toFixed(1);
      const distance = place.distance == null ? "附近" : `${place.distance < 1000 ? Math.round(place.distance) + "m" : (place.distance / 1000).toFixed(1) + "km"}`;
      return `<article class="place-card" data-place-id="${escapeHtml(place.id)}" tabindex="0" role="button" aria-label="关联地点 ${escapeHtml(place.name)}">
        <div class="place-thumb">${image ? `<img src="${escapeHtml(image)}" alt="" loading="lazy" onerror="this.remove()">` : '<div class="place-thumb-placeholder">⌂</div>'}</div>
        <div class="place-details"><h3>${escapeHtml(place.name)}</h3><p>${escapeHtml(place.area || place.address || "城市附近")}</p>
        <div class="place-rating"><span>★ ${escapeHtml(score)}</span><span>· ${escapeHtml(distance)}</span></div></div>
      </article>`;
    }).join("");
  }

  async function loadFeed({ append = false } = {}) {
    const list = $("#feed-list");
    if (!append) {
      state.feedPage = 1;
      list.innerHTML = '<div class="loading-state"><span class="loader"></span><p>正在收集附近的新鲜事</p></div>';
    }
    try {
      let result;
      if (state.feedMode === "following") {
        if (!state.token) {
          list.innerHTML = '<div class="empty-state"><p>登录后，看看你关注的人最近去了哪里。</p><button class="text-button" data-open-login>登录后查看 →</button></div>';
          return;
        }
        const params = new URLSearchParams({ lasted: String(Date.now()), ofset: "0" });
        result = await request(`${API}/posts/of/follow?${params}`);
        const records = result.data?.list || [];
        renderFeed(records, append);
        return;
      }
      result = await request(`${API}/posts/hot?current=${state.feedPage}`);
      const records = Array.isArray(result.data) ? result.data : [];
      renderFeed(records, append);
    } catch (error) {
      list.innerHTML = `<div class="empty-state"><p>${escapeHtml(error.message)}</p><button class="text-button" data-retry>重新加载 →</button></div>`;
    }
  }

  function renderFeed(posts, append) {
    const list = $("#feed-list");
    if (!posts.length && !append) {
      list.innerHTML = '<div class="empty-state"><p>这里还没有动态，先去发现附近的好去处吧。</p></div>';
      return;
    }
    const markup = posts.map((post, index) => {
      const firstImage = post.images ? post.images.split(",")[0].trim() : "";
      const hue = ["", " warm", " gold"][index % 3];
      const postTime = post.createTime ? new Date(post.createTime).toLocaleDateString("zh-CN", { month: "short", day: "numeric" }) : "刚刚";
      const isOwnPost = state.user && Number(state.user.id) === Number(post.userId);
      const cachedFollow = state.followStates.get(String(post.userId));
      const followButton = post.userId && !isOwnPost
        ? `<button type="button" class="author-follow${cachedFollow ? " is-following" : ""}" data-follow-user="${escapeHtml(post.userId)}" aria-pressed="${Boolean(cachedFollow)}">${cachedFollow ? "已关注" : "关注"}</button>`
        : "";
      return `<article class="feed-card" data-post-id="${escapeHtml(post.id)}" tabindex="0" aria-label="查看动态：${escapeHtml(post.title || "附近动态")}">
        <div class="feed-card-main">
          <div class="feed-copy">
            <div class="author-line"><span class="author-avatar">${post.icon ? `<img src="${escapeHtml(post.icon)}" alt="">` : escapeHtml((post.name || "邻").slice(0, 1))}</span><span>${escapeHtml(post.name || "附近邻居")}</span>${followButton}<time>${escapeHtml(postTime)}</time></div>
            <h3 class="feed-title">${escapeHtml(post.title || "来自附近的一条动态")}</h3>
            <p class="feed-content">${escapeHtml(post.content || "分享一次生活里的小发现。")}</p>
            <div class="feed-meta"><span>${escapeHtml(post.placeName || post.shopName || "附近生活")}</span><div class="feed-actions">
              <button class="feed-action like-button ${post.isLike ? "is-liked" : ""}" data-like="${escapeHtml(post.id)}" aria-label="点赞">
                <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M20.8 8.7c0 5.1-8.8 10-8.8 10s-8.8-4.9-8.8-10A4.7 4.7 0 0 1 12 6.4a4.7 4.7 0 0 1 8.8 2.3Z"/></svg>${Number(post.liked || 0)}
              </button><button class="feed-action comment-button" data-comment="${escapeHtml(post.id)}" aria-label="查看评论">
                <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M20 11.5a7.5 7.5 0 0 1-7.5 7.5H5l1.6-3.2A7.4 7.4 0 1 1 20 11.5Z"/></svg>${Number(post.comments || 0)}
              </button>${state.user && !isOwnPost ? `<button class="feed-action" data-report="${escapeHtml(post.id)}">举报</button>` : ""}
            </div></div>
          </div>
          <div class="feed-image">${firstImage ? `<img src="${escapeHtml(firstImage)}" alt="" loading="lazy" onerror="this.remove()">` : `<div class="feed-image-placeholder${hue}">${["⌂", "✿", "◒"][index % 3]}</div>`}</div>
        </div>
      </article>`;
    }).join("");
    if (append) list.insertAdjacentHTML("beforeend", markup);
    else list.innerHTML = markup;
    syncFollowButtons(list);
  }

  async function syncFollowButtons(root = document) {
    if (!state.token || !state.user) return;
    const buttons = [...root.querySelectorAll("[data-follow-user]")];
    const userIds = [...new Set(buttons.map((button) => button.dataset.followUser))];
    await Promise.all(userIds.map(async (userId) => {
      if (!state.followStates.has(userId)) {
        try {
          const result = await request(`${API}/follows/or/not/${encodeURIComponent(userId)}`);
          state.followStates.set(userId, Boolean(result.data));
        } catch {
          return;
        }
      }
      root.querySelectorAll(`[data-follow-user="${CSS.escape(userId)}"]`).forEach((button) => {
        const following = state.followStates.get(userId);
        button.classList.toggle("is-following", following);
        button.setAttribute("aria-pressed", String(following));
        button.textContent = following ? "已关注" : "关注";
      });
    }));
  }

  async function toggleFollow(button) {
    if (!state.token) {
      showLogin();
      return;
    }
    const userId = button.dataset.followUser;
    const wasFollowing = state.followStates.get(userId) ?? button.getAttribute("aria-pressed") === "true";
    button.disabled = true;
    try {
      await request(`${API}/follows/${encodeURIComponent(userId)}/${!wasFollowing}`, { method: "PUT" });
      state.followStates.set(userId, !wasFollowing);
      document.querySelectorAll(`[data-follow-user="${CSS.escape(userId)}"]`).forEach((item) => {
        item.classList.toggle("is-following", !wasFollowing);
        item.setAttribute("aria-pressed", String(!wasFollowing));
        item.textContent = !wasFollowing ? "已关注" : "关注";
      });
      notify(!wasFollowing ? "已关注该作者" : "已取消关注");
    } catch (error) {
      notify(error.message);
    } finally {
      button.disabled = false;
    }
  }

  async function openPostDetail(postId) {
    const dialog = $("#post-detail-modal");
    const content = $("#post-detail-content");
    content.innerHTML = '<div class="loading-state"><span class="loader"></span><p>正在加载动态</p></div>';
    dialog.showModal();
    try {
      const result = await request(`${API}/posts/${encodeURIComponent(postId)}`);
      const post = result.data;
      if (!post) throw new Error("动态暂时无法查看");
      const author = post.name || "附近邻居";
      const authorId = post.userId;
      const following = authorId ? state.followStates.get(String(authorId)) : false;
      const canFollow = authorId && (!state.user || Number(state.user.id) !== Number(authorId));
      const canReport = state.user && Number(state.user.id) !== Number(authorId);
      const images = String(post.images || "").split(",").map((image) => image.trim()).filter(Boolean);
      const place = post.placeName || post.shopName;
      const location = post.placeAddress;
      const createdAt = post.createTime ? new Date(post.createTime).toLocaleString("zh-CN") : "";
      content.innerHTML = `
        <div class="post-detail-author">
          <span class="author-avatar">${post.icon ? `<img src="${escapeHtml(post.icon)}" alt="">` : escapeHtml(author.slice(0, 1))}</span>
          <strong>${escapeHtml(author)}</strong>
          ${canFollow ? `<button type="button" class="author-follow${following ? " is-following" : ""}" data-follow-user="${escapeHtml(authorId)}" aria-pressed="${Boolean(following)}">${following ? "已关注" : "关注"}</button>` : ""}
          <time>${escapeHtml(createdAt)}</time>
        </div>
        <h2 id="post-detail-title">${escapeHtml(post.title || "来自附近的一条动态")}</h2>
        <p class="post-detail-text">${escapeHtml(post.content || "这条动态没有填写文字内容。")}</p>
        ${place ? `<div class="post-detail-place">地点：${escapeHtml(place)}${location ? `<small>${escapeHtml(location)}</small>` : ""}</div>` : ""}
        ${images.length ? `<div class="post-detail-images">${images.map((image) => `<img src="${escapeHtml(image)}" alt="${escapeHtml(post.title || "动态图片")}" loading="lazy" onerror="this.remove()">`).join("")}</div>` : ""}
        <div class="post-detail-actions">
          <button type="button" class="feed-action like-button${post.isLike ? " is-liked" : ""}" data-like="${escapeHtml(post.id)}" aria-label="点赞">
            <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M20.8 8.7c0 5.1-8.8 10-8.8 10s-8.8-4.9-8.8-10A4.7 4.7 0 0 1 12 6.4a4.7 4.7 0 0 1 8.8 2.3Z"/></svg>${Number(post.liked || 0)}
          </button>
          <button type="button" class="feed-action comment-button" data-detail-comments="${escapeHtml(post.id)}" aria-label="查看评论">
            <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M20 11.5a7.5 7.5 0 0 1-7.5 7.5H5l1.6-3.2A7.4 7.4 0 1 1 20 11.5Z"/></svg>${Number(post.comments || 0)}
          </button>
          ${canReport ? `<button type="button" class="feed-action" data-report="${escapeHtml(post.id)}">举报</button>` : ""}
        </div>`;
      syncFollowButtons(content);
    } catch (error) {
      content.innerHTML = `<div class="empty-state"><p>${escapeHtml(error.message)}</p><button type="button" class="text-button" data-close-post-detail>关闭</button></div>`;
    }
  }

  function showLogin() {
    $("#login-modal").showModal();
  }

  async function sendCode() {
    const phone = $("#phone-input").value.trim();
    if (!/^1\d{10}$/.test(phone)) {
      notify("请输入正确的 11 位手机号");
      $("#phone-input").focus();
      return;
    }
    const button = $("#send-code");
    button.disabled = true;
    try {
      await request(`${API}/users/code?phone=${encodeURIComponent(phone)}`, { method: "POST" });
      notify("验证码已生成，请查看后端控制台日志");
      let seconds = 60;
      button.textContent = `${seconds}s 后重试`;
      const timer = setInterval(() => {
        seconds -= 1;
        button.textContent = seconds ? `${seconds}s 后重试` : "获取验证码";
        if (!seconds) {
          clearInterval(timer);
          button.disabled = false;
        }
      }, 1000);
    } catch (error) {
      button.disabled = false;
      notify(error.message);
    }
  }

  async function login(event) {
    event.preventDefault();
    const phone = $("#phone-input").value.trim();
    const code = $("#code-input").value.trim();
    try {
      const result = await request(`${API}/users/login`, {
        method: "POST",
        body: JSON.stringify({ phone, code })
      });
      state.token = result.data;
      state.followStates.clear();
      localStorage.setItem(tokenKey, state.token);
      $("#login-modal").close();
      await loadMe();
      await loadFeed();
      notify("登录成功，欢迎来到附近生活圈");
      if (state.selectedPlace) $("#publish-modal").showModal();
    } catch (error) {
      notify(error.message);
    }
  }

  async function toggleLike(postId, button) {
    if (!state.token) {
      showLogin();
      return;
    }
    button.disabled = true;
    try {
      const method = button.classList.contains("is-liked") ? "DELETE" : "PUT";
      await request(`${API}/posts/like/${postId}`, { method });
      await loadFeed();
    } catch (error) {
      notify(error.message);
    } finally {
      button.disabled = false;
    }
  }

  async function publish(event) {
    event.preventDefault();
    if (!state.token) {
      $("#publish-modal").close();
      showLogin();
      return;
    }
    const payload = {
      title: $("#post-title").value.trim(),
      content: $("#post-content").value.trim(),
      images: $("#post-images").value.trim()
    };
    if (!state.selectedPlace) {
      notify("请先从附近地点中选择一个地点");
      return;
    }
    if (state.selectedPlace.provider === "AMAP") {
      Object.assign(payload, {
        placeProvider: "AMAP",
        placeId: state.selectedPlace.id,
        placeName: state.selectedPlace.name,
        placeAddress: state.selectedPlace.address,
        placeLongitude: state.selectedPlace.longitude,
        placeLatitude: state.selectedPlace.latitude
      });
    } else {
      payload.shopId = state.selectedPlace.id;
    }
    try {
      await request(`${API}/posts`, { method: "POST", body: JSON.stringify(payload) });
      $("#publish-modal").close();
      $("#publish-form").reset();
      state.selectedPlace = null;
      state.feedMode = "hot";
      document.querySelectorAll(".feed-tab").forEach((tab) => tab.classList.toggle("is-active", tab.dataset.feed === "hot"));
      await loadFeed();
      notify("动态发布成功");
    } catch (error) {
      notify(error.message);
    }
  }

  async function openComments(postId) {
    state.commentPostId = postId;
    $("#comments-list").innerHTML = '<div class="loading-inline">正在加载评论</div>';
    $("#comments-modal").showModal();
    try {
      const result = await request(`${API}/comments/${postId}?current=1`);
      const comments = Array.isArray(result.data) ? result.data : [];
      $("#comments-list").innerHTML = comments.length ? comments.map((comment) => `
        <article class="comment-row">
          <span class="comment-avatar">${escapeHtml((comment.nickname || "邻").slice(0, 1))}</span>
          <div class="comment-body"><strong>${escapeHtml(comment.nickname || "附近邻居")}</strong>
          <p>${escapeHtml(comment.content)}</p><time>${escapeHtml(comment.createdAt ? new Date(comment.createdAt).toLocaleString("zh-CN") : "")}</time></div>
        </article>`).join("") : '<div class="empty-state"><p>还没有评论，来开启这段对话吧。</p></div>';
    } catch (error) {
      $("#comments-list").innerHTML = `<div class="empty-state"><p>${escapeHtml(error.message)}</p></div>`;
    }
  }

  async function submitComment(event) {
    event.preventDefault();
    if (!state.token) {
      $("#comments-modal").close();
      showLogin();
      return;
    }
    const input = $("#comment-content");
    const content = input.value.trim();
    if (!content || !state.commentPostId) return;
    try {
      await request(`${API}/comments/${state.commentPostId}`, {
        method: "POST",
        body: JSON.stringify({ content })
      });
      input.value = "";
      await openComments(state.commentPostId);
      await loadFeed();
      notify("评论已发布");
    } catch (error) {
      notify(error.message);
    }
  }

  function searchPlaces() {
    const query = $("#search-input").value.trim();
    if (!query) {
      notify("输入店名或关键词试试");
      return;
    }
    loadPlaces({ search: query });
    $("#nearby-list").scrollIntoView({ behavior: "smooth", block: "center" });
  }

  function setView(view) {
    document.querySelectorAll(".nav-link").forEach((button) => button.classList.toggle("is-active", button.dataset.view === view));
    state.activeView = view;
    if (view === "following") {
      setFeedMode("following");
      document.querySelector(".feed-section").scrollIntoView({ behavior: "smooth", block: "start" });
    } else if (view === "nearby") {
      document.querySelector(".nearby-panel").scrollIntoView({ behavior: "smooth", block: "center" });
    } else {
      setFeedMode("hot");
      window.scrollTo({ top: 0, behavior: "smooth" });
    }
  }

  function setFeedMode(mode) {
    state.feedMode = mode;
    document.querySelectorAll(".feed-tab").forEach((tab) => tab.classList.toggle("is-active", tab.dataset.feed === mode));
    loadFeed();
  }

  document.addEventListener("click", (event) => {
    const category = event.target.closest("[data-category]");
    const like = event.target.closest("[data-like]");
    const place = event.target.closest("[data-place-id]");
    const amapPlaceButton = event.target.closest("[data-amap-place]");
    const feedTab = event.target.closest("[data-feed]");
    const nav = event.target.closest("[data-view]");
    const follow = event.target.closest("[data-follow-user]");
    const report = event.target.closest("[data-report]");
    const feedCard = event.target.closest("[data-post-id]");
    if (category) {
      const value = category.dataset.category;
      state.activeCategory = value === "all" ? null : value;
      document.querySelectorAll(".category-item").forEach((item) => item.classList.toggle("is-selected", item === category));
      loadPlaces();
    }
    if (like) toggleLike(like.dataset.like, like);
    if (follow) {
      event.stopPropagation();
      toggleFollow(follow);
    }
    if (report) {
      event.stopPropagation();
      const reason = prompt("请简要说明举报原因");
      if (reason && reason.trim()) {
        request(`${API}/posts/${encodeURIComponent(report.dataset.report)}/reports`, {
          method: "POST",
          body: JSON.stringify({ reason: reason.trim() })
        }).then(() => notify("举报已提交，平台会尽快处理"))
          .catch((error) => notify(error.message));
      }
    }
    if (amapPlaceButton) {
      const poi = state.amapPlaces.find((item) => String(item.id) === amapPlaceButton.dataset.amapPlace);
      if (poi) {
        state.selectedPlace = {
          provider: "AMAP",
          id: String(poi.id),
          name: poi.name || "附近地点",
          address: [poi.adname, poi.address].filter(Boolean).join(" "),
          longitude: poi.location?.lng ?? null,
          latitude: poi.location?.lat ?? null
        };
        $("#post-place").value = state.selectedPlace.name;
        if (state.token) $("#publish-modal").showModal();
        else showLogin();
      }
    }
    if (place) {
      state.selectedPlace = {
        provider: "LOCAL",
        id: Number(place.dataset.placeId),
        name: place.querySelector("h3")?.textContent || "附近地点"
      };
      $("#post-place").value = place.dataset.placeId;
      notify("已选中地点，可在发布动态时关联");
    }
    if (feedTab) setFeedMode(feedTab.dataset.feed);
    if (nav) setView(nav.dataset.view);
    if (event.target.closest("#publish-button") || event.target.closest("#join-button")) {
      if (state.token) $("#publish-modal").showModal();
      else showLogin();
    }
    if (event.target.closest("#account-button")) {
      if (!state.token) showLogin();
      else if (confirm("要退出当前账号吗？")) {
        request(`${API}/users/logout`, { method: "POST" }).catch(() => {});
        state.token = null;
        state.user = null;
        state.followStates.clear();
        localStorage.removeItem(tokenKey);
        updateAccount();
        setFeedMode("hot");
        notify("已退出登录");
      }
    }
    if (event.target.closest("#send-code")) sendCode();
    if (event.target.closest("#search-button")) searchPlaces();
    if (event.target.closest("#refresh-nearby")) loadPlaces();
    if (event.target.closest("#all-nearby") || event.target.closest("#explore-nearby") || event.target.closest("#banner-explore")) {
      document.querySelector(".nearby-panel").scrollIntoView({ behavior: "smooth", block: "center" });
    }
    if (event.target.closest("[data-open-login]")) showLogin();
    if (event.target.closest("[data-retry]")) loadFeed();
    const comment = event.target.closest("[data-comment]");
    if (comment) openComments(comment.dataset.comment);
    const detailComments = event.target.closest("[data-detail-comments]");
    if (detailComments) {
      $("#post-detail-modal").close();
      openComments(detailComments.dataset.detailComments);
    }
    if (event.target.closest("[data-close-post-detail]")) $("#post-detail-modal").close();
    if (feedCard && !event.target.closest("button, a, input, textarea")) openPostDetail(feedCard.dataset.postId);
  });

  document.addEventListener("keydown", (event) => {
    const feedCard = event.target.closest("[data-post-id]");
    if (feedCard && !event.target.closest("button, a, input, textarea") && (event.key === "Enter" || event.key === " ")) {
      event.preventDefault();
      openPostDetail(feedCard.dataset.postId);
    }
  });

  $("#search-input").addEventListener("keydown", (event) => {
    if (event.key === "Enter") searchPlaces();
  });
  $("#login-form").addEventListener("submit", login);
  $("#publish-form").addEventListener("submit", publish);
  $("#comment-form").addEventListener("submit", submitComment);
  $("#load-more").addEventListener("click", () => {
    if (state.feedMode === "hot") {
      state.feedPage += 1;
      loadFeed({ append: true });
    } else {
      notify("关注动态流暂使用游标分页");
    }
  });
  $("#location-select-button").addEventListener("click", openLocationPicker);
  $("#location-search-form").addEventListener("submit", (event) => {
    event.preventDefault();
    searchPickerLocations($("#location-search-input").value);
  });
  $("#location-picker-results").addEventListener("click", (event) => {
    const result = event.target.closest("[data-location-candidate]");
    if (result) choosePickerCandidate(Number(result.dataset.locationCandidate));
  });
  $("#picker-current-location").addEventListener("click", useCurrentLocationInPicker);
  $("#confirm-location").addEventListener("click", async () => {
    if (!state.pendingLocation) return;
    const label = $("#location-picker-selection").textContent;
    try {
      await applyLocation(state.pendingLocation, label, "selected");
      $("#location-picker-modal").close();
    } catch (error) {
      notify(error.message);
    }
  });
  $("#location-button").addEventListener("click", async (event) => {
    const button = event.currentTarget;
    const label = button.querySelector("span");
    button.disabled = true;
    button.title = "正在获取当前位置";
    button.setAttribute("aria-label", "正在获取当前位置");
    label.textContent = "定位中";
    try {
      const AMap = await loadAmapSdk();
      const position = await getDeviceLocation(AMap);
      const location = { longitude: position.getLng(), latitude: position.getLat() };
      const address = await locationLabel(AMap, position);
      await applyLocation(location, address, "current");
    } catch (error) {
      label.textContent = state.useAmapPlaces ? "已选择位置" : "当前位置";
      button.title = "点击获取当前位置";
      button.setAttribute("aria-label", "点击获取当前位置");
      const detail = error?.message || error?.info;
      notify(detail ? `定位失败：${detail}` : "定位失败，请检查浏览器的位置权限后重试");
    } finally {
      button.disabled = false;
    }
  });

  updateAccount();
  loadMe().then(loadFeed);
  loadCategories();
  loadPlaces();
})();
