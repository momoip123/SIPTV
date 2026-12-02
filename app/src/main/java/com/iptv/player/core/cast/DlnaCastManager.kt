package com.iptv.player.core.cast

import android.content.Context
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper
import org.fourthline.cling.UpnpServiceImpl
import org.fourthline.cling.controlpoint.ActionCallback
import org.fourthline.cling.model.action.ActionInvocation
import org.fourthline.cling.model.message.UpnpResponse
import org.fourthline.cling.model.meta.RemoteDevice
import org.fourthline.cling.model.meta.RemoteService
import org.fourthline.cling.model.types.ServiceType
import org.fourthline.cling.registry.DefaultRegistryListener
import org.fourthline.cling.registry.Registry

/**
 * DLNA 投屏管理器（只用 cling-core，不注册任何 Android Service）。
 *
 * 生命周期：searchDevices() 会自动创建并启动 UpnpServiceImpl；
 * stopCast() 只停止电视端播放；release() 关闭 UPnP 服务并释放 MulticastLock。
 */
class DlnaCastManager(context: Context) {

    /** 发现的可投屏设备（只保留支持 AVTransport 的设备） */
    data class DlnaDevice(
        val id: String,
        val name: String,
        val device: RemoteDevice
    )

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var upnpService: UpnpServiceImpl? = null
    private var multicastLock: WifiManager.MulticastLock? = null

    /** 已发现设备，按 udn 去重，避免 SSDP 重复通告刷屏 */
    private val discovered = LinkedHashMap<String, DlnaDevice>()

    private var currentRenderer: RemoteDevice? = null
    private var currentRendererName: String? = null

    /** 设备发现回调（主线程） */
    var onDeviceFound: ((DlnaDevice) -> Unit)? = null
    /** 搜索结束回调（超时后触发） */
    var onSearchFinished: (() -> Unit)? = null
    /** 投屏/停止等异步错误回调（主线程） */
    var onError: ((String) -> Unit)? = null

    val isCasting: Boolean get() = currentRenderer != null
    val castingDeviceName: String? get() = currentRendererName

    private val avTransportType = ServiceType("schemas-upnp-org", "AVTransport", 1)

    // ---------------------------------------------------------------- 生命周期

    /** 懒创建 UPnP 服务：首次搜索时启动，避免一进 App 就占用端口 */
    private fun ensureService(): UpnpServiceImpl {
        upnpService?.let { return it }
        // cling-core 的 UpnpServiceImpl 在构造时即完成路由器/控制点初始化，
        // 这里手动 new 后接上监听即可（2.1.2 没有单独的 startup() 方法）。
        val service = UpnpServiceImpl(CastUpnpServiceConfiguration())
        service.registry.addListener(registryListener)
        upnpService = service
        return service
    }

    /** 搜索前拿组播锁，否则部分机型收不到 SSDP 通告 */
    private fun acquireMulticastLock() {
        val lock = multicastLock ?: run {
            val wifi = appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            wifi.createMulticastLock("dlna_lock").apply { setReferenceCounted(true) }
                .also { multicastLock = it }
        }
        if (!lock.isHeld) lock.acquire()
    }

    private fun releaseMulticastLock() {
        multicastLock?.let { if (it.isHeld) it.release() }
    }

    // ---------------------------------------------------------------- 设备发现

    private val registryListener = object : DefaultRegistryListener() {
        override fun remoteDeviceAdded(registry: Registry, device: RemoteDevice) {
            // 只有提供 AVTransport 服务的设备才是可投屏的 MediaRenderer
            val avService = device.findService(avTransportType) ?: return
            if (avService.actions.isEmpty()) return
            val name = device.details?.friendlyName ?: return
            val id = device.identity?.udn?.toString() ?: device.details?.baseURL?.toString() ?: return
            val item = DlnaDevice(id, name, device)
            synchronized(discovered) { discovered[id] = item }
            mainHandler.post { onDeviceFound?.invoke(item) }
        }

        override fun remoteDeviceRemoved(registry: Registry, device: RemoteDevice) {
            val id = device.identity?.udn?.toString() ?: return
            synchronized(discovered) { discovered.remove(id) }
        }
    }

    /**
     * 开始搜索。会保证服务已启动 + 组播锁已持有。
     * 6 秒后回调 onSearchFinished（SSDP 是持续被动的，之后仍可能继续发现设备）。
     */
    fun searchDevices(timeoutMs: Long = 6000) {
        synchronized(discovered) { discovered.clear() }
        try {
            acquireMulticastLock()
            val service = ensureService()
            service.controlPoint.search()
        } catch (e: Throwable) {
            mainHandler.post { onError?.invoke(e.message ?: "启动投屏服务失败") }
            return
        }
        mainHandler.removeCallbacks(searchTimeout)
        mainHandler.postDelayed(searchTimeout, timeoutMs)
    }

    private val searchTimeout = Runnable { onSearchFinished?.invoke() }

    // ---------------------------------------------------------------- 投屏

    /**
     * 投屏直播流：先 SetAVTransportURI（带 DIDL-Lite 元数据），成功后立刻 Play。
     * 失败统一回调 onError（主线程）。
     */
    fun cast(
        target: DlnaDevice,
        url: String,
        title: String,
        mime: String = LiveMetadataBuilder.detectMime(url),
        onStarted: (() -> Unit)? = null
    ) {
        try {
            val service = ensureService()
            val avService = target.device.findService(avTransportType)
                ?: return postError("该设备不支持 AVTransport，无法投屏")

            // 直播流必须带 DIDL-Lite 元数据 + protocolInfo，否则多数电视会拒绝
            val metadata = LiveMetadataBuilder.build(title, url, mime)
            val invocation = buildInvocation(
                avService,
                "SetAVTransportURI",
                "InstanceID" to "0",
                "CurrentURI" to url,
                "CurrentURIMetaData" to metadata
            ) ?: return postError("电视不支持设置播放地址")

            service.controlPoint.execute(object : ActionCallback(invocation) {
                override fun success(actionInvocation: ActionInvocation<*>) {
                    // URI 设置成功后才发 Play，否则电视没有可播内容
                    sendPlay(avService, target)
                    mainHandler.post {
                        currentRenderer = target.device
                        currentRendererName = target.name
                        onStarted?.invoke()
                    }
                }

                override fun failure(
                    actionInvocation: ActionInvocation<*>,
                    operation: UpnpResponse,
                    defaultMsg: String
                ) {
                    postError(defaultMsg.ifBlank { "设置投屏地址失败" })
                }
            })
        } catch (e: Throwable) {
            postError(e.message ?: "投屏失败")
        }
    }

    /** 把参数塞进 ActionInvocation；设备缺少该 action 时返回 null */
    private fun buildInvocation(
        avService: RemoteService,
        actionName: String,
        vararg args: Pair<String, Any>
    ): ActionInvocation<RemoteService>? {
        val action = avService.getAction(actionName) ?: return null
        val invocation = ActionInvocation(action)
        args.forEach { (name, value) -> invocation.setInput(name, value) }
        return invocation
    }

    private fun sendPlay(avService: RemoteService, target: DlnaDevice) {
        try {
            val service = upnpService ?: return postError("投屏服务已关闭")
            val invocation = buildInvocation(
                avService,
                "Play",
                "InstanceID" to "0",
                "Speed" to "1"
            ) ?: return postError("电视不支持 Play")
            service.controlPoint.execute(object : ActionCallback(invocation) {
                override fun success(actionInvocation: ActionInvocation<*>) = Unit
                override fun failure(
                    actionInvocation: ActionInvocation<*>,
                    operation: UpnpResponse,
                    defaultMsg: String
                ) {
                    postError(defaultMsg.ifBlank { "启动电视播放失败" })
                }
            })
        } catch (e: Throwable) {
            postError(e.message ?: "启动电视播放失败")
        }
    }

    /** 停止电视端播放（直播不支持 seek，只调用 Stop） */
    fun stopCast(onStopped: (() -> Unit)? = null) {
        val renderer = currentRenderer
        val service = upnpService
        val avService = renderer?.findService(avTransportType)
        if (service == null || avService == null) {
            currentRenderer = null
            currentRendererName = null
            mainHandler.post { onStopped?.invoke() }
            return
        }
        try {
            val invocation = buildInvocation(avService, "Stop", "InstanceID" to "0")
            if (invocation == null) {
                currentRenderer = null
                currentRendererName = null
                mainHandler.post { onStopped?.invoke() }
                return
            }
            service.controlPoint.execute(object : ActionCallback(invocation) {
                override fun success(actionInvocation: ActionInvocation<*>) {
                    mainHandler.post {
                        currentRenderer = null
                        currentRendererName = null
                        onStopped?.invoke()
                    }
                }

                override fun failure(
                    actionInvocation: ActionInvocation<*>,
                    operation: UpnpResponse,
                    defaultMsg: String
                ) {
                    // 停止失败也把本地状态清掉，避免 UI 卡在“投屏中”
                    mainHandler.post {
                        currentRenderer = null
                        currentRendererName = null
                        onStopped?.invoke()
                    }
                    postError(defaultMsg.ifBlank { "停止投屏失败" })
                }
            })
        } catch (e: Throwable) {
            currentRenderer = null
            currentRendererName = null
            mainHandler.post { onStopped?.invoke() }
            postError(e.message ?: "停止投屏失败")
        }
    }

    /** 释放资源：关闭 UPnP 服务、摘掉监听、释放组播锁 */
    fun release() {
        mainHandler.removeCallbacks(searchTimeout)
        currentRenderer = null
        currentRendererName = null
        upnpService?.let { service ->
            runCatching { service.registry.removeListener(registryListener) }
            runCatching { service.shutdown() }
        }
        upnpService = null
        releaseMulticastLock()
        synchronized(discovered) { discovered.clear() }
    }

    private fun postError(message: String) {
        mainHandler.post { onError?.invoke(message) }
    }
}
