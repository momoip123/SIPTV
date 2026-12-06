/*
 * SIPTV 网页频道注入脚本
 *
 * 目标：打开一个 H5 直播页，让页面里的 <video> 直接铺满全屏自动播放，
 * 不再显示下载引导条、频道标题、节目单这些和视频无关的内容。
 *
 * 做法：
 * 1. 用 position:fixed 把 <video> 提升成最顶层全屏画面，不依赖具体页面结构；
 * 2. 隐藏常见的播放器控件/引导层（TideCMS 系的 #videoControls、#video-action 等）；
 * 3. Android WebView 内核不支持原生 HLS，m3u8 交给注入的 hls.js 接管；
 * 4. 自动起播并持续保活，播放状态通过 SiptvBridge 回传给原生层。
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

    function report(state, detail) {
        try {
            if (window.SiptvBridge) window.SiptvBridge.onState(state, detail || '');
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

    var hls = null;
    var ticks = 0;
    var playing = false;
    var lastReason = '';

    function pickVideo() {
        return document.querySelector('#player video') || document.querySelector('video');
    }

    function attachHls(video, src) {
        if (hls || !window.Hls) return;
        try {
            hls = new window.Hls({ enableWorker: true, lowLatencyMode: true, backBufferLength: 30 });
            hls.on(window.Hls.Events.ERROR, function (_, data) {
                if (data && data.fatal) {
                    lastReason = data.details || 'hls-error';
                    report('retry', lastReason);
                }
            });
            hls.loadSource(src);
            hls.attachMedia(video);
            window.__siptvHls = hls;
        } catch (e) {
            hls = null;
            lastReason = String(e);
            report('error', lastReason);
        }
    }

    function tick() {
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
        video.controls = false;
        video.setAttribute('playsinline', '');
        video.setAttribute('webkit-playsinline', 'true');

        var src = video.getAttribute('src') || video.currentSrc || '';
        var nativeHls = video.canPlayType('application/vnd.apple.mpegurl') !== '';
        if (src && /\.m3u8/i.test(src) && !hls && !nativeHls) {
            attachHls(video, src);
        }
        if (video.paused) {
            var p = video.play();
            if (p && p.catch) p.catch(function () {});
        }
        if (!video.paused && video.readyState >= 2) {
            if (!playing) {
                playing = true;
                report('playing', '');
            }
        }
    }

    setInterval(tick, 400);

    // 页面自带的播放按钮：部分内核要它先完成初始化，1.2 秒还没起播就替用户点一下
    setTimeout(function () {
        if (playing) return;
        var btn = document.getElementById('video-action-play');
        if (btn) { try { btn.click(); } catch (e) {} }
    }, 1200);

    // 视频层错误直接回传，原生层据此提示重试
    document.addEventListener('error', function (event) {
        var el = event.target;
        if (el && el.tagName === 'VIDEO') report('error', 'media-error');
    }, true);

    report('ready', '');
})();
