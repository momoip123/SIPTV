/*
 * SIPTV 网页频道注入脚本 v5
 *
 * 目标：打开一个 H5 直播页，让画面铺满全屏自动播放并**持续可用**：
 * 1. 挂钩页面网络请求，自动抓出真正的 m3u8 地址（含接口返回的 JSON）
 * 2. 自己用 hls.js 接管播放，不依赖页面那套控件
 * 3. 地址失效（manifest 404 / 长时间无画面）时自动重取：先原地重载，
 *    再用页面自己的取流接口重新拿一次地址，最后才刷新页面兜底
 * 4. 全程把状态回传给原生层，原生层只在真起不来时才提示失败
 *
 * v5 关键改动：**自己造一个 video，不再接管页面那个**
 *   老版本把 hls 挂在页面自己的 <video> 上，页面播放器同时也握着同一个节点，
 *   它一切码率、一重连、一缓冲就 loadSource/seek，画面被重置，封面层随之露出。
 *   现象就是“播放不稳定、时不时弹出视频封面”。现在改成：
 *     - 新建 #siptv-own-video 全屏盖在最上层，hls 只往它上面灌流
 *     - 页面自己的 video 一律暂停并隐藏，它爱怎么折腾都影响不到画面
 *     - 页面新插的封面层/遮罩层用 MutationObserver + 巡检压掉
 *
 * v4 修复（保留）：
 *   - 注入时机：document-start 时 head/documentElement 可能还是 null，
 *     老版本直接抛异常把整个脚本打断，而 __siptvInjected 已置 true，
 *     后续重试全被跳过 —— 脚本随机“根本没生效”。现在等 documentElement
 *     就绪再启动，每段独立 try/catch，只有启动成功才落 __siptvBooted。
 */
(function () {
    if (window.__siptvBooted) return;
    if (window.__siptvBooting) return;
    window.__siptvBooting = true;

    var MAX_Z = '2147483647';

    function report(code, detail) {
        try {
            if (window.SiptvBridge) window.SiptvBridge.onState(code, detail || '');
        } catch (e) { /* 桥未就绪时忽略 */ }
    }

    function safe(fn) {
        try { return fn(); } catch (e) {
            try { report('error', 'init:' + (e && e.message)); } catch (_) {}
            return null;
        }
    }

    var CSS = [
        'html,body{background:#000 !important;margin:0 !important;padding:0 !important;overflow:hidden !important;height:100% !important;}',
        '.download_app,.main-content,.program-list,.live-detail,.date-list{display:none !important;}',
        'header>.player-cover,header>.td-liveid,header>.videourl,header>.globalid{display:none !important;}',
        'header{margin:0 !important;padding:0 !important;background:transparent !important;}',
        '#player{position:fixed !important;left:0 !important;top:0 !important;width:100vw !important;height:100vh !important;margin:0 !important;padding:0 !important;background:#000 !important;overflow:hidden !important;z-index:auto !important;transform:none !important;}',
        '#siptv-own-video{display:block !important;visibility:visible !important;opacity:1 !important;position:fixed !important;left:0 !important;top:0 !important;width:100vw !important;height:100vh !important;max-width:none !important;max-height:none !important;object-fit:contain !important;background:#000 !important;background-image:none !important;z-index:2147483647 !important;transform:none !important;filter:none !important;}',
        'video:not(#siptv-own-video){display:none !important;visibility:hidden !important;pointer-events:none !important;}',
        '#videoControls,#video-action,.live-tips,#video-loading,.videoHidden,.J_live,#video-fillscreen{display:none !important;}',
        '#video-cover,.video-cover,.player-cover,.video-poster,.video-poster-wrap,.poster-wrap,.live-cover,.video-cover-img,#video-cover-img,#video-poster{display:none !important;visibility:hidden !important;}',
        'iframe{position:fixed !important;left:0 !important;top:0 !important;width:100vw !important;height:100vh !important;border:0 !important;z-index:2147483647 !important;background:#000 !important;}'
    ].join('\n');

    function applyStyle() {
        var root = document.head || document.documentElement;
        if (!root) return false;
        var old = document.getElementById('siptv-css');
        if (old && old.__siptvV === 5) return true;
        if (old && old.parentNode) old.parentNode.removeChild(old);
        var style = document.createElement('style');
        style.id = 'siptv-css';
        style.__siptvV = 5;
        style.type = 'text/css';
        style.appendChild(document.createTextNode(CSS));
        root.appendChild(style);
        return true;
    }

    /* ================= 状态 ================= */
    var state = {
        url: '',            // 当前播放的 m3u8
        own: null,          // 我们自己造的 video
        hls: null,
        captured: [],       // 抓到的地址，最近的在前
        apis: [],           // 抓到的取流请求，用于失效后重放
        recovering: false,
        reloads: 0,
        lastHealthyAt: Date.now(),
        lastTime: -1,
        playing: false,
        hidden: 0,
        lastSwitchAt: 0
    };

    /* ================= 抓地址 ================= */
    var M3U8_RE = /https?:\/\/[^\s"'<>\\]+?\.m3u8[^\s"'<>\\]*/i;

    function extract(text) {
        if (!text || typeof text !== 'string') return '';
        var m = text.match(M3U8_RE);
        return m ? m[0].replace(/\\\//g, '/') : '';
    }

    function rememberApi(url, method, body) {
        if (!url || /\.m3u8|\.ts(\?|$)/i.test(url)) return;
        for (var i = 0; i < state.apis.length; i++) {
            if (state.apis[i].url === url) return;
        }
        state.apis.unshift({ url: url, method: method || 'GET', body: body || null });
        if (state.apis.length > 8) state.apis.pop();
    }

    /** 页面自己的 video，用来压住它，别跟我们的抢画面和声音 */
    function pageVideo() {
        var list = document.querySelectorAll('video');
        for (var i = 0; i < list.length; i++) {
            if (list[i] !== state.own) return list[i];
        }
        return null;
    }

    /** 我们自己的全屏 video：页面播放器怎么重载都碰不到它 */
    function ensureOwnVideo() {
        if (state.own && state.own.isConnected) return state.own;
        if (!document.body) return null;
        var old = document.getElementById('siptv-own-video');
        if (old && old.parentNode) old.parentNode.removeChild(old);
        var v = document.createElement('video');
        v.id = 'siptv-own-video';
        v.setAttribute('playsinline', '');
        v.setAttribute('webkit-playsinline', 'true');
        v.setAttribute('autoplay', '');
        v.playsInline = true;
        v.controls = false;
        v.style.cssText =
            'position:fixed!important;left:0!important;top:0!important;width:100vw!important;' +
            'height:100vh!important;object-fit:contain!important;background:#000!important;' +
            'z-index:2147483647!important;display:block!important;visibility:visible!important;' +
            'opacity:1!important;transform:none!important;filter:none!important;';
        document.body.appendChild(v);
        state.own = v;
        return v;
    }

    /** 页面那个 video 一律暂停、静音、抽掉源，避免跟我们同时出声、同时抢解码 */
    function quietPageVideo() {
        var pv = pageVideo();
        if (!pv) return;
        try {
            if (!pv.paused) pv.pause();
            pv.muted = true;
            pv.setAttribute('muted', '');
            pv.style.setProperty('display', 'none', 'important');
            pv.style.setProperty('visibility', 'hidden', 'important');
            pv.style.setProperty('pointer-events', 'none', 'important');
        } catch (e) {}
    }

    function play(video) {
        if (!video) return;
        var p = video.play();
        if (p && p.catch) p.catch(function () {});
    }

    /** 同一路流只是 token / 时间戳变了，不要重建播放实例，否则画面每几秒归零一次 */
    function sameStream(a, b) {
        if (!a || !b) return false;
        if (a === b) return true;
        try {
            var ua = new URL(a);
            var ub = new URL(b);
            return ua.host === ub.host && ua.pathname === ub.pathname;
        } catch (e) {
            return false;
        }
    }

    function adopt(url) {
        if (!url) return;
        if (state.captured.indexOf(url) < 0) {
            state.captured.unshift(url);
            if (state.captured.length > 6) state.captured.pop();
        }
        // 同一个 path 的地址只在刷新 token，记下最新地址用于失效重载，不打断当前播放
        if (state.url && sameStream(state.url, url)) {
            state.url = url;
            return;
        }
        if (state.url === url && state.hls && state.hls.media) return;
        // 正在正常播放时，10 秒内不再切到别的地址，避免页面轮询把画面反复打断
        if (state.hls && state.own && !state.own.paused && state.url &&
            Date.now() - state.lastSwitchAt < 10000) {
            return;
        }
        state.lastSwitchAt = Date.now();
        state.url = url;
        attach(url);
    }

    /* ================= 把画面钉死在全屏最上层 ================= */
    function enforceVideo(video) {
        if (!video || !video.style) return;
        var s = video.style;
        s.setProperty('display', 'block', 'important');
        s.setProperty('visibility', 'visible', 'important');
        s.setProperty('opacity', '1', 'important');
        s.setProperty('position', 'fixed', 'important');
        s.setProperty('left', '0', 'important');
        s.setProperty('top', '0', 'important');
        s.setProperty('right', 'auto', 'important');
        s.setProperty('bottom', 'auto', 'important');
        s.setProperty('width', '100vw', 'important');
        s.setProperty('height', '100vh', 'important');
        s.setProperty('max-width', 'none', 'important');
        s.setProperty('max-height', 'none', 'important');
        s.setProperty('object-fit', 'contain', 'important');
        s.setProperty('background-color', '#000', 'important');
        s.setProperty('background-image', 'none', 'important');
        s.setProperty('z-index', MAX_Z, 'important');
        s.setProperty('transform', 'none', 'important');
        s.setProperty('filter', 'none', 'important');
        s.setProperty('clip-path', 'none', 'important');
        try {
            if (video.hasAttribute('poster')) video.removeAttribute('poster');
            if (video.poster) video.poster = '';
        } catch (e) {}
        video.controls = false;
    }

    var VW = 0;
    var VH = 0;

    function viewport() {
        VW = window.innerWidth || document.documentElement.clientWidth || 0;
        VH = window.innerHeight || document.documentElement.clientHeight || 0;
    }

    /** 覆盖视口 45% 以上、又不是 video 祖先的元素，基本就是封面层/遮罩层/开屏层 */
    function isCoverLayer(el) {
        var r;
        try { r = el.getBoundingClientRect(); } catch (e) { return false; }
        if (!r || r.width <= 0 || r.height <= 0) return false;
        if (r.width * r.height < VW * VH * 0.45) return false;
        try {
            var cs = window.getComputedStyle(el);
            if (cs && (cs.display === 'none' || cs.visibility === 'hidden')) return false;
        } catch (e) {}
        return true;
    }

    function hideLayer(el) {
        if (!el || el.nodeType !== 1) return;
        try {
            el.style.setProperty('display', 'none', 'important');
            el.style.setProperty('visibility', 'hidden', 'important');
            el.setAttribute('data-siptv-hidden', '1');
            state.hidden++;
        } catch (e) {}
    }

    /** 我们的 video 直接挂在 body 上，所以候选就是 body 的直系子元素，量很小 */
    function coverCandidates(video) {
        var out = [];
        if (!document.body) return out;
        var tops = document.body.children;
        for (var i = 0; i < tops.length; i++) {
            var el = tops[i];
            if (!el || el === video) continue;
            if (el.contains(video)) continue;
            out.push(el);
        }
        return out;
    }

    var lastSweepAt = 0;

    function sweep(video) {
        var now = Date.now();
        if (now - lastSweepAt < 250) return;
        lastSweepAt = now;
        if (!video || !video.isConnected) return;
        viewport();
        if (!VW || !VH) return;

        try {
            var named = document.querySelectorAll(
                '#video-cover,.video-cover,.player-cover,.video-poster,.video-poster-wrap,' +
                '.poster-wrap,.live-cover,.video-cover-img,#video-cover-img,#video-poster'
            );
            for (var k = 0; k < named.length; k++) {
                var m = named[k];
                if (m === video || m.contains(video)) continue;
                hideLayer(m);
            }
        } catch (e) {}

        var cands = coverCandidates(video);
        for (var i = 0; i < cands.length; i++) {
            var el = cands[i];
            if (el.getAttribute && el.getAttribute('data-siptv-hidden') === '1') continue;
            if (isCoverLayer(el)) hideLayer(el);
        }
    }

    /* ================= 播放（hls.js 灌进我们自己的 video） ================= */
    function attach(url) {
        var video = ensureOwnVideo();
        if (!video) {
            setTimeout(function () { attach(url); }, 300);
            return;
        }
        enforceVideo(video);
        quietPageVideo();

        var nativeHls = false;
        try { nativeHls = video.canPlayType('application/vnd.apple.mpegurl') !== ''; } catch (e) {}
        if (nativeHls) {
            video.src = url;
            play(video);
            return;
        }
        if (!window.Hls) {
            // 没有 hls.js 时只能退化为页面自己的播放器
            var pv = pageVideo();
            if (pv) {
                pv.style.setProperty('display', 'block', 'important');
                pv.style.setProperty('visibility', 'visible', 'important');
                play(pv);
            }
            return;
        }
        try {
            if (state.hls) { try { state.hls.destroy(); } catch (e) {} }
            var hls = new window.Hls({
                enableWorker: true,
                lowLatencyMode: true,
                backBufferLength: 30,
                manifestLoadingMaxRetry: 2,
                levelLoadingMaxRetry: 2,
                fragLoadingMaxRetry: 2
            });
            hls.on(window.Hls.Events.ERROR, function (_, data) { onHlsError(data); });
            hls.on(window.Hls.Events.MANIFEST_PARSED, function () { play(video); });
            hls.on(window.Hls.Events.FRAG_LOADED, function () { state.lastHealthyAt = Date.now(); });
            hls.loadSource(url);
            hls.attachMedia(video);
            state.hls = hls;
            window.__siptvHls = hls;
            play(video);
        } catch (e) {
            report('error', 'hls:' + e.message);
        }
    }

    function onHlsError(data) {
        if (!data || !data.fatal) return;
        if (data.type === 'mediaError' && state.hls) {
            try { state.hls.recoverMediaError(); return; } catch (e) {}
        }
        scheduleRecover();
    }

    /* ================= 自愈 ================= */
    function scheduleRecover() {
        if (state.recovering) return;
        state.recovering = true;
        report('refreshing', '');
        retryCurrent();
    }

    function retryCurrent() {
        if (!state.url || !state.hls) { refetch(); return; }
        try { state.hls.loadSource(state.url); } catch (e) {}
        setTimeout(function () {
            if (isHealthy()) {
                state.recovering = false;
                report('playing', '');
                return;
            }
            refetch();
        }, 3000);
    }

    function refetch() {
        var apis = state.apis.slice();
        if (!apis.length) { reloadPage(); return; }
        var idx = 0;
        function next() {
            if (idx >= apis.length) { reloadPage(); return; }
            var api = apis[idx++];
            requestText(api).then(function (text) {
                var url = extract(text);
                if (url && url !== state.url) {
                    state.recovering = false;
                    adopt(url);
                    return;
                }
                next();
            }).catch(function () { next(); });
        }
        next();
    }

    function requestText(api) {
        var init = {
            method: api.method || 'GET',
            credentials: 'omit',
            cache: 'no-store'
        };
        if (api.body) {
            init.body = api.body;
            try {
                init.headers = { 'Content-Type': 'application/x-www-form-urlencoded' };
            } catch (e) {}
        }
        return fetch(api.url, init).then(function (r) { return r.text(); });
    }

    function reloadPage() {
        // 刷新会闪一下封面，所以限制次数：5 分钟内最多 2 次，再失败就明确报错
        if (state.reloads >= 2) {
            state.recovering = false;
            report('error', 'refresh-failed');
            return;
        }
        state.reloads++;
        report('reload', String(state.reloads));
        setTimeout(function () {
            try { location.reload(); } catch (e) {}
        }, 800);
    }

    function isHealthy() {
        var v = state.own;
        if (!v || v.paused || v.readyState < 2) return false;
        var t = v.currentTime;
        if (t > state.lastTime + 0.05) {
            state.lastTime = t;
            state.lastHealthyAt = Date.now();
            return true;
        }
        return Date.now() - state.lastHealthyAt < 5000;
    }

    /* ================= 网络钩子 ================= */
    function hookNetwork() {
        var XHR = window.XMLHttpRequest;
        if (XHR && !XHR.__siptvHooked) {
            var rawOpen = XHR.prototype.open;
            var rawSend = XHR.prototype.send;
            XHR.prototype.open = function (method, url) {
                this.__siptv = { method: method, url: url };
                return rawOpen.apply(this, arguments);
            };
            XHR.prototype.send = function (body) {
                var xhr = this;
                xhr.addEventListener('load', function () {
                    var text = '';
                    try {
                        if (!xhr.responseType || xhr.responseType === 'text') text = xhr.responseText;
                    } catch (e) {}
                    var url = extract(text);
                    if (url) {
                        if (xhr.__siptv) rememberApi(xhr.__siptv.url, xhr.__siptv.method, body);
                        adopt(url);
                    }
                });
                return rawSend.apply(this, arguments);
            };
            XHR.__siptvHooked = true;
        }

        if (window.fetch && !window.fetch.__siptvHooked) {
            var rawFetch = window.fetch;
            var wrappedFetch = function (input, init) {
                var reqUrl = typeof input === 'string' ? input : (input && input.url) || '';
                return rawFetch.apply(this, arguments).then(function (resp) {
                    try {
                        resp.clone().text().then(function (text) {
                            var url = extract(text);
                            if (url) {
                                rememberApi(reqUrl, (init && init.method) || 'GET', init && init.body);
                                adopt(url);
                            }
                        }).catch(function () {});
                    } catch (e) {}
                    return resp;
                });
            };
            wrappedFetch.__siptvHooked = true;
            window.fetch = wrappedFetch;
        }
    }

    function scanPerformance() {
        // 已经在正常播放就不要再去资源时间线里找别的地址，免得把画面切来切去
        if (state.url && isHealthy()) return;
        try {
            var entries = performance.getEntriesByType('resource');
            for (var i = entries.length - 1; i >= 0; i--) {
                var name = entries[i].name || '';
                if (/\.m3u8/i.test(name)) {
                    adopt(name);
                    break;
                }
            }
        } catch (e) {}
    }

    /* ================= 启动 ================= */
    var ticks = 0;

    function init() {
        safe(applyStyle);
        setInterval(function () { safe(applyStyle); }, 1500);
        document.addEventListener('DOMContentLoaded', function () { safe(applyStyle); });

        safe(hookNetwork);
        safe(scanPerformance);
        setInterval(function () { safe(scanPerformance); }, 5000);

        setInterval(function () {
            ticks++;
            safe(applyStyle);

            var video = ensureOwnVideo();
            if (!video) return;

            // 页面播放器的一切动作都影响不到我们，但它的声音要压掉
            quietPageVideo();
            enforceVideo(video);
            if (ticks % 2 === 1) sweep(video);

            if (ticks > 50 && !state.url) {
                report('error', document.querySelectorAll('iframe').length > 0 ? 'iframe' : 'no-video');
            }

            if (video.paused) play(video);

            if (!video.paused && video.readyState >= 2) {
                if (!state.playing) {
                    state.playing = true;
                    state.recovering = false;
                    report('playing', '');
                }
            }
        }, 400);

        /* 页面新插入的封面层 / 遮罩层立刻处理 */
        safe(function () {
            var mo = new MutationObserver(function () {
                var v = state.own;
                if (v) safe(function () { sweep(v); });
            });
            if (document.body) {
                mo.observe(document.body, { childList: true, subtree: true });
            } else {
                document.addEventListener('DOMContentLoaded', function () {
                    safe(function () { if (document.body) mo.observe(document.body, { childList: true, subtree: true }); });
                });
            }
        });

        setInterval(function () {
            var v = state.own;
            if (!v) return;
            safe(function () { quietPageVideo(); enforceVideo(v); sweep(v); });
        }, 1500);

        /* 15 秒没有任何画面推进就当作地址失效，自动重新取流 */
        setInterval(function () {
            if (!state.url) return;
            if (state.recovering) return;
            if (Date.now() - state.lastHealthyAt < 15000) return;
            scheduleRecover();
        }, 4000);

        // 页面自带的播放按钮：部分内核要它先完成初始化
        setTimeout(function () {
            if (state.playing) return;
            var btn = document.getElementById('video-action-play');
            if (btn) { try { btn.click(); } catch (e) {} }
        }, 1200);

        document.addEventListener('error', function (event) {
            var el = event.target;
            if (el && el === state.own) state.lastHealthyAt = 0;
        }, true);

        report('ready', '');
    }

    /** 等 documentElement 就绪再启动，最多重试 60 次（约 2.4s），失败也不锁死后续注入 */
    function start() {
        if (window.__siptvBooted) return;
        if (!document.documentElement) {
            var tries = (window.__siptvTries || 0) + 1;
            window.__siptvTries = tries;
            if (tries > 60) { window.__siptvBooting = false; return; }
            setTimeout(start, 40);
            return;
        }
        try {
            init();
            window.__siptvBooted = true;
            window.__siptvInjected = true;
        } catch (e) {
            try { report('error', 'boot:' + (e && e.message)); } catch (_) {}
        } finally {
            window.__siptvBooting = false;
        }
    }

    start();
})();
