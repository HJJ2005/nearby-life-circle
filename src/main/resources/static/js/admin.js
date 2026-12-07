(() => {
  const token = localStorage.getItem("nearby-circle-token");
  const pageState = { posts: 1, reports: 1, postTotal: 0, reportTotal: 0 };
  const $ = (selector) => document.querySelector(selector);
  const escapeHtml = (value = "") => String(value).replace(/[&<>"']/g, (char) => ({
    "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;"
  })[char]);
  const stateName = (value) => Number(value) === 2 ? "已下架" : "公开";
  const showNotice = (message) => { $("#notice").textContent = message; };

  async function request(path, options = {}) {
    const headers = new Headers(options.headers || {});
    headers.set("authorization", token || "");
    if (options.body) headers.set("Content-Type", "application/json");
    const response = await fetch(path, { ...options, headers });
    if (response.status === 401) throw new Error("登录状态已失效，请先登录首页");
    if (response.status === 403) throw new Error("当前账号没有管理员权限");
    const result = await response.json();
    if (!response.ok || result.success === false) {
      throw new Error(result.errorMsg || `请求失败 (${response.status})`);
    }
    return result;
  }

  async function loadPosts() {
    const status = $("#post-status").value;
    const query = new URLSearchParams({ current: String(pageState.posts) });
    if (status) query.set("status", status);
    const result = await request(`/api/v1/admin/content/posts?${query}`);
    const posts = result.data || [];
    pageState.postTotal = result.total || 0;
    $("#post-page-label").textContent = `第 ${pageState.posts} 页 · 共 ${pageState.postTotal} 条`;
    $("#post-prev").disabled = pageState.posts <= 1;
    $("#post-next").disabled = pageState.posts * 20 >= pageState.postTotal;
    $("#post-list").innerHTML = posts.length ? posts.map((post) => `
      <article class="row">
        <div><h3>${escapeHtml(post.title || "未命名动态")}</h3>
          <p>动态 ${escapeHtml(post.id)} · 用户 ${escapeHtml(post.userId)} · ${escapeHtml(post.createTime || "")}</p>
          <p>${escapeHtml(post.content || "")}</p></div>
        <div class="row-actions"><span class="state ${Number(post.status) === 2 ? "state-hidden" : ""}">${stateName(post.status)}</span>
          <button class="button ${Number(post.status) === 2 ? "" : "button-danger"}" data-post-status="${escapeHtml(post.id)}" data-next-status="${Number(post.status) === 2 ? "0" : "2"}">
            ${Number(post.status) === 2 ? "恢复公开" : "下架"}
          </button></div>
      </article>`).join("") : '<div class="empty">没有符合条件的动态</div>';
  }

  async function loadReports() {
    const result = await request(`/api/v1/admin/content/reports?current=${pageState.reports}`);
    const reports = result.data || [];
    pageState.reportTotal = result.total || 0;
    $("#report-page-label").textContent = `第 ${pageState.reports} 页 · 共 ${pageState.reportTotal} 条`;
    $("#report-prev").disabled = pageState.reports <= 1;
    $("#report-next").disabled = pageState.reports * 20 >= pageState.reportTotal;
    $("#report-list").innerHTML = reports.length ? reports.map((report) => `
      <article class="row">
        <div><h3>动态 ${escapeHtml(report.postId)} 的举报</h3>
          <p>举报人 ${escapeHtml(report.reporterId)} · ${escapeHtml(report.createTime || "")}</p>
          <p>${escapeHtml(report.reason)}</p></div>
        <div class="row-actions"><span class="state ${Number(report.status) === 0 ? "state-pending" : "state-done"}">${Number(report.status) === 0 ? "待处理" : "已处理"}</span>
          ${Number(report.status) === 0 ? `<button class="button" data-resolve-report="${escapeHtml(report.id)}">标记已处理</button>` : ""}
        </div>
      </article>`).join("") : '<div class="empty">暂无举报记录</div>';
  }

  async function refresh() {
    showNotice("");
    try {
      await Promise.all([loadPosts(), loadReports()]);
      $("#session-state").textContent = "管理员会话已连接";
    } catch (error) {
      $("#session-state").textContent = token ? "无权访问或会话已失效" : "请先登录首页";
      showNotice(error.message);
    }
  }

  document.addEventListener("click", async (event) => {
    const statusButton = event.target.closest("[data-post-status]");
    const resolveButton = event.target.closest("[data-resolve-report]");
    if (!statusButton && !resolveButton) return;
    const button = statusButton || resolveButton;
    button.disabled = true;
    try {
      if (statusButton) {
        await request(`/api/v1/admin/content/posts/${encodeURIComponent(statusButton.dataset.postStatus)}/status`, {
          method: "PUT",
          body: JSON.stringify({ status: Number(statusButton.dataset.nextStatus) })
        });
        showNotice("动态状态已更新");
      } else {
        await request(`/api/v1/admin/content/reports/${encodeURIComponent(resolveButton.dataset.resolveReport)}/resolve`, {
          method: "PUT"
        });
        showNotice("举报已标记为处理完成");
      }
      await refresh();
    } catch (error) {
      showNotice(error.message);
      button.disabled = false;
    }
  });
  $("#refresh-button").addEventListener("click", refresh);
  $("#post-status").addEventListener("change", () => {
    pageState.posts = 1;
    loadPosts();
  });
  $("#post-prev").addEventListener("click", () => {
    if (pageState.posts > 1) {
      pageState.posts -= 1;
      loadPosts().catch((error) => showNotice(error.message));
    }
  });
  $("#post-next").addEventListener("click", () => {
    if (pageState.posts * 20 < pageState.postTotal) {
      pageState.posts += 1;
      loadPosts().catch((error) => showNotice(error.message));
    }
  });
  $("#report-prev").addEventListener("click", () => {
    if (pageState.reports > 1) {
      pageState.reports -= 1;
      loadReports().catch((error) => showNotice(error.message));
    }
  });
  $("#report-next").addEventListener("click", () => {
    if (pageState.reports * 20 < pageState.reportTotal) {
      pageState.reports += 1;
      loadReports().catch((error) => showNotice(error.message));
    }
  });
  refresh();
})();
