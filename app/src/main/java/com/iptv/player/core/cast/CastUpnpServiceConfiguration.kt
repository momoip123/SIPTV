package com.iptv.player.core.cast

import org.fourthline.cling.UpnpServiceConfiguration
import org.fourthline.cling.binding.xml.DeviceDescriptorBinder
import org.fourthline.cling.binding.xml.ServiceDescriptorBinder
import org.fourthline.cling.binding.xml.UDA10DeviceDescriptorBinderSAXImpl
import org.fourthline.cling.binding.xml.UDA10ServiceDescriptorBinderSAXImpl
import org.fourthline.cling.model.Namespace
import org.fourthline.cling.model.meta.RemoteDeviceIdentity
import org.fourthline.cling.model.meta.RemoteService
import org.fourthline.cling.model.types.ServiceType
import org.fourthline.cling.transport.impl.DatagramIOConfigurationImpl
import org.fourthline.cling.transport.impl.DatagramIOImpl
import org.fourthline.cling.transport.impl.DatagramProcessorImpl
import org.fourthline.cling.transport.impl.GENAEventProcessorImpl
import org.fourthline.cling.transport.impl.MulticastReceiverConfigurationImpl
import org.fourthline.cling.transport.impl.MulticastReceiverImpl
import org.fourthline.cling.transport.impl.NetworkAddressFactoryImpl
import org.fourthline.cling.transport.impl.SOAPActionProcessorImpl
import org.fourthline.cling.transport.spi.DatagramIO
import org.fourthline.cling.transport.spi.DatagramProcessor
import org.fourthline.cling.transport.spi.GENAEventProcessor
import org.fourthline.cling.transport.spi.MulticastReceiver
import org.fourthline.cling.transport.spi.SOAPActionProcessor
import org.fourthline.cling.model.message.StreamRequestMessage
import org.fourthline.cling.model.message.StreamResponseMessage
import org.fourthline.cling.model.message.UpnpHeaders
import org.fourthline.cling.model.message.UpnpRequest
import org.fourthline.cling.model.message.UpnpResponse
import org.fourthline.cling.transport.impl.StreamClientConfigurationImpl
import org.fourthline.cling.transport.impl.StreamServerConfigurationImpl
import org.fourthline.cling.transport.spi.InitializationException
import org.fourthline.cling.transport.spi.NetworkAddressFactory
import org.fourthline.cling.transport.spi.StreamClient
import org.fourthline.cling.transport.spi.StreamServer
import org.fourthline.cling.transport.Router
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executor
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * 自定义 UPnP 服务配置。
 *
 * 关键点：cling-core 的 DefaultUpnpServiceConfiguration 在 Android 上会直接抛
 * "Unsupported runtime environment"（要求改用 cling-android 的 Service），
 * 所以这里不继承它，而是完整实现 UpnpServiceConfiguration 接口：
 * - StreamClient 换成 OkHttp（默认实现基于 HttpURLConnection，Android 上不可用）
 * - StreamServer 换成最小 TCP 实现（默认实现依赖 Android 上不存在的 com.sun.net.httpserver）
 * 其余组播/数据报/XML 处理器仍复用 cling-core 的实现。
 */
class CastUpnpServiceConfiguration : UpnpServiceConfiguration {

    private val defaultExecutorService = Executors.newCachedThreadPool()
    private val datagramProcessor: DatagramProcessor = DatagramProcessorImpl()
    private val soapActionProcessor: SOAPActionProcessor = SOAPActionProcessorImpl()
    private val genaEventProcessor: GENAEventProcessor = GENAEventProcessorImpl()
    private val deviceDescriptorBinder: DeviceDescriptorBinder = UDA10DeviceDescriptorBinderSAXImpl()
    private val serviceDescriptorBinder: ServiceDescriptorBinder = UDA10ServiceDescriptorBinderSAXImpl()
    private val namespace = Namespace()

    private val streamClient by lazy { OkHttpStreamClient() }

    override fun createNetworkAddressFactory(): NetworkAddressFactoryImpl = NetworkAddressFactoryImpl()

    override fun getDatagramProcessor(): DatagramProcessor = datagramProcessor

    override fun getSoapActionProcessor(): SOAPActionProcessor = soapActionProcessor

    override fun getGenaEventProcessor(): GENAEventProcessor = genaEventProcessor

    override fun createStreamClient(): StreamClient<*> = streamClient

    override fun createMulticastReceiver(networkAddressFactory: NetworkAddressFactory): MulticastReceiver<*> =
        MulticastReceiverImpl(MulticastReceiverConfigurationImpl("239.255.255.250", 1900))

    override fun createDatagramIO(networkAddressFactory: NetworkAddressFactory): DatagramIO<*> =
        DatagramIOImpl(DatagramIOConfigurationImpl())

    override fun createStreamServer(networkAddressFactory: NetworkAddressFactory): StreamServer<*> =
        QuietStreamServer()

    override fun getMulticastReceiverExecutor(): Executor = defaultExecutorService

    override fun getDatagramIOExecutor(): Executor = defaultExecutorService

    override fun getStreamServerExecutorService(): ExecutorService = defaultExecutorService

    override fun getDeviceDescriptorBinderUDA10(): DeviceDescriptorBinder = deviceDescriptorBinder

    override fun getServiceDescriptorBinderUDA10(): ServiceDescriptorBinder = serviceDescriptorBinder

    override fun getExclusiveServiceTypes(): Array<ServiceType> = emptyArray()

    override fun getRegistryMaintenanceIntervalMillis(): Int = 1000

    override fun getAliveIntervalMillis(): Int = 0

    override fun isReceivedSubscriptionTimeoutIgnored(): Boolean = false

    override fun getRemoteDeviceMaxAgeSeconds(): Int? = null

    override fun getDescriptorRetrievalHeaders(identity: RemoteDeviceIdentity?): UpnpHeaders = UpnpHeaders()

    override fun getEventSubscriptionHeaders(service: RemoteService?): UpnpHeaders = UpnpHeaders()

    override fun getAsyncProtocolExecutor(): Executor = defaultExecutorService

    override fun getSyncProtocolExecutorService(): ExecutorService = defaultExecutorService

    override fun getNamespace(): Namespace = namespace

    override fun getRegistryMaintainerExecutor(): Executor = defaultExecutorService

    override fun getRegistryListenerExecutor(): Executor = defaultExecutorService

    override fun shutdown() {
        runCatching { streamClient.stop() }
        defaultExecutorService.shutdownNow()
    }
}

/** 用 OkHttp 发 SOAP/HTTP 请求：Android 上没有 cling 依赖的 com.sun HTTP 客户端 */
internal class OkHttpStreamClient : StreamClient<StreamClientConfigurationImpl> {

    private val configuration = StreamClientConfigurationImpl(Executors.newCachedThreadPool())

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()

    override fun getConfiguration(): StreamClientConfigurationImpl = configuration

    override fun sendRequest(message: StreamRequestMessage): StreamResponseMessage? {
        val method = message.operation.getHttpMethodName()
        val url = message.uri.toString()
        val bodyBytes = if (message.hasBody()) message.bodyBytes else null
        val contentType = message.headers["Content-Type"]?.firstOrNull()
            ?.toMediaTypeOrNull()

        val builder = Request.Builder().url(url)
        message.headers.forEach { (name, values) ->
            // OkHttp 自己会补 Host/Content-Length，重复设置会报错
            if (!name.equals("host", true) && !name.equals("content-length", true)) {
                values.forEach { builder.addHeader(name, it) }
            }
        }
        val body = when {
            bodyBytes != null -> bodyBytes.toRequestBody(contentType)
            method == UpnpRequest.Method.POST.httpName -> ByteArray(0).toRequestBody(contentType)
            else -> null
        }
        builder.method(method, body)

        val response = httpClient.newCall(builder.build()).execute()
        response.use { res ->
            val result = StreamResponseMessage(UpnpResponse(res.code, res.message))
            val headers = res.headers.toMultimap()
            if (headers.isNotEmpty()) result.headers = UpnpHeaders(headers)
            res.body?.string()?.takeIf { it.isNotEmpty() }?.let { result.setBody(it) }
            return result
        }
    }

    override fun stop() {
        httpClient.dispatcher.executorService.shutdown()
        configuration.requestExecutorService.shutdown()
    }
}

/** 最小 TCP 服务：接收连接后直接回 404，仅用于满足 Router 的端口需求 */
internal class QuietStreamServer : StreamServer<StreamServerConfigurationImpl> {

    private val configuration = StreamServerConfigurationImpl(0)
    @Volatile private var running = false
    private var serverSocket: ServerSocket? = null

    override fun getConfiguration(): StreamServerConfigurationImpl = configuration

    override fun getPort(): Int = serverSocket?.localPort ?: 0

    override fun init(address: InetAddress, router: Router) {
        try {
            serverSocket = ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(address, configuration.listenPort), 20)
            }
        } catch (e: Exception) {
            throw InitializationException("无法绑定 UPnP 端口", e)
        }
    }

    override fun run() {
        running = true
        while (running) {
            val client = try {
                serverSocket?.accept() ?: break
            } catch (e: Exception) {
                break
            }
            runCatching { respondNotFound(client) }
            runCatching { client.close() }
        }
    }

    private fun respondNotFound(client: Socket) {
        val input: InputStream = client.getInputStream()
        // 简单读掉请求头，避免对端 write 阻塞
        val buffer = ByteArray(1024)
        input.read(buffer)
        val output: OutputStream = client.getOutputStream()
        val body = "Not Found"
        output.write(
            ("HTTP/1.1 404 Not Found\r\n" +
                "Content-Length: ${body.length}\r\n" +
                "Connection: close\r\n\r\n" + body).toByteArray()
        )
        output.flush()
    }

    override fun stop() {
        running = false
        runCatching { serverSocket?.close() }
        serverSocket = null
    }
}
