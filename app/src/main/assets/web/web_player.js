/*
 * SIPTV 网页频道注入脚本 v2
 *
 * 目标：打开一个 H5 直播页，让画面铺满全屏自动播放并**持续可用**：
 * 1. 挂钩页面网络请求，自动抓出真正的 m3u8 地址（含接口返回的 JSON）
 * 2. 自己用 hls.js 接管播放，不依赖页面那套控件
 * 3. 地址失效（manifest 404 / 长时间无画面）时自动重取：先原地重载，
 *    再用页面自己的取流接口重新拿一次地址，最后才刷新页面兜底
 * 4. 全程把状态回传给原生层，原生层只在真起不来时才提示失败
 */
(function () {
    if (window.__siptvInjected) return;
    window.__siptvInjected = true;

    var CSS = [
        'html,body{background:#000 !important;margin:0 !important;padding:0 !important;overflow:hidden !important;height:100% !important;}',
        '.download_app,.main-content,.program-list,.live-detail,.date-list{display:none !important;}',
        'header>.player-cover,header>.td-liveid,header>.videourl,header>.globalid{display:none !important;}',
        'header{margin:0 !important;padding:0 !important;background:transparent !important;}',
        '#player{position:fixed !important;left:0 !important;top:0 !important;width:100vw !important;height:100vh !important;margin:0 !important;padding:0 !important;background:#000 !important;overflow:hidden !important;}',
        'video{position:fixed !important;left:0 !important;top:0 !important;width:100vw !important;height:100vh !important;max-width:none !important;max-height:none !important;object-fit:contain !important;background:#000 !important;z-index:2147483000 !important;}',
        '#videoControls,#video-action,.live-tips,#video-loading,.videoHidden,.J_live,#video-fillscreen{display:none !important;}',
        'iframe{position:fixed !important;left:0 !important;top:0 !important;width:100vw !important;height:100vh !important;border:0 !important;z-index:2147483000 !important;background:#000 !important;}'
    ].join('\n');

    function report(code, detail) {
        try {
            if (window.SiptvBridge) window.SiptvBridge.onState(code, detail || '');
        } catch (e) { /* 桥未就绪时忽略 */ }
    }

    function applyStyle() {
        if (document.getElementById('siptv-css')) return;
        var style = document.createElement('style');
        style.id = 'siptv-css';
        style.type = 'text/css';
        style.appendChild(document.createTextNode(CSS));
        (document.head || document.documentElement).appendChild(style);
    }

    applyStyle();
    setInterval(applyStyle, 1500);
    document.addEventListener('DOMContentLoaded', applyStyle);

    /* ================= 状态 ================= */
    var state = {
        url: '',            // 当前播放的 m3u8
        video: null,
        hls: null,
        captured: [],       // 抓到的地址，最近的在前
        apis: [],           // 抓到的取流请求，用于失效后重放
        recovering: false,
        reloaded: false,
        lastHealthyAt: Date.now(),
        lastTime: -1,
        playing: false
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

    function pickVideo() {
        return document.querySelector('#player video') || document.querySelector('video');
    }

    function adopt(url) {
        if (!url) return;
        if (state.captured.indexOf(url) < 0) {
            state.captured.unshift(url);
            if (state.captured.length > 6) state.captured.pop();
        }
        if (state.url === url && state.hls && state.hls.media) return;
        state.url = url;
        attach(url);
    }

    function play(video) {
        if (!video) return;
        var p = video.play();
        if (p && p.catch) p.catch(function () {});
    }

    /* ================= 播放（hls.js 接管） ================= */
    function attach(url) {
        var video = pickVideo();
        if (!video) {
            setTimeout(function () { attach(url); }, 500);
            return;
        }
        state.video = video;
        video.controls = false;
        video.setAttribute('playsinline', '');
        video.setAttribute('webkit-playsinline', 'true');

        var nativeHls = video.canPlayType('application/vnd.apple.mpegurl') !== '';
        if (nativeHls) {
            video.src = url;
            play(video);
            return;
        }
        if (!window.Hls) {
            // 没有 hls.js 时退化为页面自己的播放器
            play(video);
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
        // 先原地重载一次：CDN 抖动、切片偶发 404 时这一步就能恢复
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
            credentials: 'include',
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
        if (state.reloaded) {
            state.recovering = false;
            report('error', 'refresh-failed');
            return;
        }
        state.reloaded = true;
        setTimeout(function () {
            try { location.reload(); } catch (e) {}
        }, 800);
    }

    function isHealthy() {
        var v = state.video || pickVideo();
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

    /** 页面可能在脚本注入前就用原生方式请求过 m3u8，从资源时间线补捞 */
    function scanPerformance() {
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

    scanPerformance();
    setInterval(scanPerformance, 5000);

    /* ================= 起播保活 ================= */
    var ticks = 0;
    setInterval(function () {
        ticks++;
        applyStyle();

        var video = pickVideo();
        if (!video) {
            if (ticks === 40 && document.querySelectorAll('iframe').length > 0) {
                report('error', 'iframe');
            } else if (ticks > 50) {
                report('error', 'no-video');
            }
            return;
        }
        state.video = video;
        video.controls = false;

        var src = video.getAttribute('src') || video.currentSrc || '';
        if (!state.url && /\.m3u8/i.test(src)) adopt(src);

        if (video.paused) play(video);

        if (!video.paused && video.readyState >= 2) {
            if (!state.playing) {
                state.playing = true;
                state.recovering = false;
                report('playing', '');
            }
        }
    }, 400);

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
        if (el && el.tagName === 'VIDEO') state.lastHealthyAt = 0;
    }, true);

    report('ready', '');
})();
