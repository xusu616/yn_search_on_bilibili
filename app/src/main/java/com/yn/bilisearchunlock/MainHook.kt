package com.yn.bilisearchunlock

import android.app.Application
import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.os.Handler
import android.os.Looper
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage
import java.util.Collections
import java.util.WeakHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/**
 * Main-process hook.
 *
 * Hooks are installed only after the host Application has initialized. Some
 * companion integrations initialize SharedPreferences from their own
 * Application lifecycle; loading Moss classes earlier caused a startup NPE.
 */
class MainHook : IXposedHookLoadPackage {
    @Volatile
    private var hostApplication: Application? = null
    private val pendingQuery = AtomicReference<String?>(null)
    private val pendingQueryAt = AtomicLong(0L)
    private val lastHandoffAt = AtomicLong(0L)

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != TargetApp.PACKAGE) return
        if (lpparam.processName != lpparam.packageName) return

        log("loading in ${lpparam.packageName}/${lpparam.processName}")
        installHooksAfterApplicationCreated(lpparam)
    }

    private fun installHooksAfterApplicationCreated(lpparam: XC_LoadPackage.LoadPackageParam) {
        val installed = AtomicBoolean(false)
        val markInstalled = object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                val application = param.thisObject as? Application ?: return
                if (application.packageName != TargetApp.PACKAGE) return
                hostApplication = application
                if (!installed.compareAndSet(false, true)) return

                Handler(Looper.getMainLooper()).postDelayed({
                    try {
                        installHooks(lpparam.classLoader)
                    } catch (t: Throwable) {
                        warn("deferred hook installation failed", t)
                    }
                }, HOOK_INSTALL_DELAY_MS)
            }
        }

        try {
            XposedHelpers.findAndHookMethod(
                Application::class.java,
                "onCreate",
                markInstalled,
            )
            log("hook installation deferred until Application.onCreate")
        } catch (t: Throwable) {
            installed.set(false)
            warn("failed to schedule deferred hook installation", t)
        }
    }

    private fun installHooks(classLoader: ClassLoader) {
        hookSearchEntry(classLoader)
        hookMetadataProviders(classLoader)
        hookHttp1Interceptor(classLoader)
        hookGrpcInterceptor(classLoader)
        hookRestIdentity(classLoader)
        hookSearchResponse(classLoader)
        hookHistoryHolder(classLoader, "SearchHistoryHolderB", "v2", "h")
        hookHistoryHolder(classLoader, "SearchHistoryHolderC", "z2", "g")

        log("hooks installed")
    }

    private fun hookSearchEntry(classLoader: ClassLoader) {
        try {
            val loader = loadClass("com.bilibili.search2.result.BiliMainSearchResultDataLoader", classLoader)
            var hooked = 0
            for (method in loader.declaredMethods) {
                if (method.name != "f" && method.name != "g") continue
                if (method.parameterTypes.firstOrNull() != String::class.java) continue

                XposedBridge.hookMethod(method, object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        SearchRequestScope.enter()
                        val query = param.args.firstOrNull() as? String
                        if (!query.isNullOrBlank()) {
                            pendingQuery.set(query)
                            pendingQueryAt.set(System.currentTimeMillis())
                        }
                        logDebug("${method.name}: queryLength=${query?.length ?: 0} args=${param.args.size}")
                    }

                    override fun afterHookedMethod(param: MethodHookParam) {
                        SearchRequestScope.leave()
                    }
                })
                hooked += 1
            }
            if (hooked == 0) warn("search data loader methods were not found")
            else log("search request scope hooked ($hooked methods)")
        } catch (t: Throwable) {
            warn("search data loader hook failed", t)
        }
    }

    private fun hookMetadataProviders(classLoader: ClassLoader) {
        try {
            val provider = loadClass("r51.a", classLoader)
            hookProvider(provider, "n", IdentityPayload::rewriteMetadata)
            hookProvider(provider, "k", IdentityPayload::rewriteDevice)
            log("gRPC identity providers hooked")
        } catch (t: Throwable) {
            warn("gRPC identity provider hook failed", t)
        }
    }

    private fun hookProvider(
        providerClass: Class<*>,
        methodName: String,
        rewrite: (ByteArray) -> ByteArray,
    ) {
        val method = providerClass.declaredMethods.firstOrNull {
            it.name == methodName && it.parameterTypes.isEmpty()
        } ?: throw NoSuchMethodException("${providerClass.name}.$methodName()")

        XposedBridge.hookMethod(method, object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                if (!mustRewriteSearchIdentity()) return
                val source = param.result as? ByteArray ?: return
                val rewritten = rewrite(source)
                if (!rewritten.contentEquals(source)) {
                    param.result = rewritten
                    logDebug("rewrote $methodName ${source.size}->${rewritten.size} bytes")
                }
            }
        })
    }

    private fun mustRewriteSearchIdentity(): Boolean {
        val application = hostApplication ?: return false
        if (!RuntimeSettings.searchEnabled(application)) return false
        SearchRequestScope.current()?.let { return it }
        val stack = Thread.currentThread().stackTrace
        if (RuntimeSettings.preserveSearchPage(application)) {
            return stack.any(SearchRequestPolicy::isResultFrame)
        }
        return stack.any { frame ->
            val className = frame.className
            className.contains("BiliMainSearchResultDataLoader") ||
                className.contains("SearchMossKtx") ||
                className.contains("polymer.app.search")
        }
    }

    private fun hookHttp1Interceptor(classLoader: ClassLoader) {
        try {
            val interceptor = loadClass("l61.a", classLoader)
            val method = interceptor.declaredMethods.firstOrNull {
                it.name == "intercept" && it.parameterTypes.size == 1
            } ?: throw NoSuchMethodException("l61.a.intercept")

            XposedBridge.hookMethod(method, requestScopeHook { param ->
                httpRequestUrl(param.args.firstOrNull())
            })
            log("HTTP/1.1 search scope hooked")
        } catch (t: Throwable) {
            warn("HTTP/1.1 search scope hook failed", t)
        }
    }

    private fun hookGrpcInterceptor(classLoader: ClassLoader) {
        // HTTP/2 call descriptors are not available inside the wrapped call.
        // Associate the wrapper returned by `a()` with its full RPC name, then
        // open a scope only while that wrapper executes.
        val rpcNames = Collections.synchronizedMap(WeakHashMap<Any, String>())
        try {
            val interceptor = loadClass("x51.a", classLoader)
            val createCall = interceptor.declaredMethods.firstOrNull {
                it.name == "a" && it.parameterTypes.size == 3
            } ?: throw NoSuchMethodException("x51.a.a")

            XposedBridge.hookMethod(createCall, object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    val wrapper = param.result ?: return
                    val rpcName = extractGrpcMethodName(param.args.firstOrNull()) ?: return
                    rpcNames[wrapper] = rpcName
                    logDebug("gRPC call $rpcName")
                }
            })

            val wrapper = loadClass("x51.a\$a", classLoader)
            val executeCall = wrapper.declaredMethods.firstOrNull {
                it.name == "e" && it.parameterTypes.size == 2
            } ?: throw NoSuchMethodException("x51.a\$a.e")

            XposedBridge.hookMethod(executeCall, requestScopeHook { param ->
                rpcNames[param.thisObject]
            })
            log("gRPC HTTP/2 search scope hooked")
        } catch (t: Throwable) {
            warn("gRPC HTTP/2 search scope hook failed", t)
        }
    }

    private fun hookRestIdentity(classLoader: ClassLoader) {
        try {
            val base = loadClass("com.bilibili.okretro.interceptor.DefaultRequestInterceptor", classLoader)
            val intercept = base.declaredMethods.firstOrNull {
                it.name == "intercept" && it.parameterTypes.size == 1
            }
            if (intercept != null) {
                XposedBridge.hookMethod(intercept, requestScopeHook { param ->
                    httpRequestUrl(param.args.firstOrNull())
                })
            }

            hookCommonParams(base)
            runCatching {
                hookCommonParams(loadClass("com.bilibili.lib.accounts.AuthInterceptor", classLoader))
            }
            log("REST search identity hooked")
        } catch (t: Throwable) {
            warn("REST search identity hook failed", t)
        }
    }

    private fun hookSearchResponse(classLoader: ClassLoader) {
        try {
            val handler = loadClass(
                "com.bapis.bilibili.polymer.app.search.v1." +
                    "SearchMossKtxKt\$suspendSearchAll\$\$inlined\$suspendCall\$1",
                classLoader,
            )
            var hooked = 0
            for (method in handler.declaredMethods) {
                if (method.name != "onNext" || method.parameterTypes.size != 1) continue
                XposedBridge.hookMethod(method, object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val response = param.args.firstOrNull() ?: return
                        val itemCount = runCatching {
                            XposedHelpers.callMethod(response, "getItemCount") as? Number
                        }.getOrNull()
                        val page = runCatching {
                            XposedHelpers.callMethod(response, "getPage") as? Number
                        }.getOrNull()
                        logDebug("SearchAll response items=${itemCount ?: "?"} page=${page ?: "?"}")
                        if (itemCount?.toInt() == 0) {
                            handoffToInternationalSearch()
                        } else {
                            pendingQuery.set(null)
                        }
                    }
                })
                hooked += 1
            }
            if (hooked == 0) warn("SearchAll response method was not found")
            else log("SearchAll response diagnostics hooked")
        } catch (t: Throwable) {
            warn("SearchAll response diagnostics hook failed", t)
        }
    }

    private fun hookCommonParams(interceptorClass: Class<*>) {
        val method = interceptorClass.declaredMethods.firstOrNull {
            it.name == "addCommonParam" &&
                it.parameterTypes.size == 1 &&
                Map::class.java.isAssignableFrom(it.parameterTypes[0])
        } ?: return

        XposedBridge.hookMethod(method, object : XC_MethodHook() {
            @Suppress("UNCHECKED_CAST")
            override fun afterHookedMethod(param: MethodHookParam) {
                if (SearchRequestScope.current() != true) return
                val application = hostApplication ?: return
                if (!RuntimeSettings.searchEnabled(application)) return
                val map = param.args.firstOrNull() as? MutableMap<Any?, Any?> ?: return
                map["mobi_app"] = SearchIdentityProfile.MOBI_APP
                map["channel"] = SearchIdentityProfile.CHANNEL
                map["build"] = SearchIdentityProfile.BUILD.toString()
                logDebug("rewrote REST identity in ${interceptorClass.name}")
            }
        })
    }

    /**
     * Optional emergency path retained for terms that still return an empty
     * SearchAll response. It does not replace the primacy direct-identity path.
     */
    private fun handoffToInternationalSearch() {
        val requestedQuery = pendingQuery.getAndSet(null) ?: return
        val application = hostApplication ?: return
        if (!RuntimeSettings.searchEnabled(application)) return
        if (!RuntimeSettings.fallbackEnabled(application)) return
        val requestedAt = pendingQueryAt.get()
        val now = System.currentTimeMillis()
        if (now - requestedAt > QUERY_VALIDITY_MS) return
        if (now - lastHandoffAt.get() < HANDOFF_COOLDOWN_MS) return

        for (packageName in INTERNATIONAL_PACKAGES) {
            val intent = Intent(Intent.ACTION_SEARCH).apply {
                component = ComponentName(packageName, INTERNATIONAL_SEARCH_ACTIVITY)
                putExtra(SearchManager.QUERY, requestedQuery)
                putExtra("query", requestedQuery)
                putExtra("keyword", requestedQuery)
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP,
                )
            }
            try {
                application.startActivity(intent)
                lastHandoffAt.set(now)
                log("handed off empty search to $packageName")
                return
            } catch (_: ActivityNotFoundException) {
                logDebug("international search activity not found in $packageName")
            } catch (t: Throwable) {
                warn("search handoff to $packageName failed", t)
                return
            }
        }
    }

    private fun httpRequestUrl(requestOrChain: Any?): String? {
        val request = callSafely(requestOrChain, "request") ?: requestOrChain ?: return null
        return callSafely(request, "url")?.toString()
    }

    private fun requestScopeHook(requestName: (XC_MethodHook.MethodHookParam) -> String?): XC_MethodHook {
        return object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                val name = requestName(param) ?: return
                if (!SearchRequestPolicy.isSearchRequest(name)) return
                val application = hostApplication ?: return
                val rewrite = SearchRequestPolicy.shouldRewrite(
                    name,
                    RuntimeSettings.preserveSearchPage(application),
                )
                SearchRequestScope.enter(rewrite)
                param.setObjectExtra(REQUEST_SCOPE_KEY, true)
            }

            override fun afterHookedMethod(param: MethodHookParam) {
                if (param.getObjectExtra(REQUEST_SCOPE_KEY) == true) SearchRequestScope.leave()
            }
        }
    }

    private fun hookHistoryHolder(
        classLoader: ClassLoader,
        className: String,
        bindMethod: String,
        expandedField: String,
    ) {
        try {
            val holder = loadClass("com.bilibili.search2.stardust.history.$className", classLoader)
            val expanded = holder.getDeclaredField(expandedField).apply { isAccessible = true }
            require(expanded.type == Boolean::class.javaPrimitiveType)
            val bind = holder.getDeclaredMethod(
                bindMethod,
                List::class.java,
                String::class.java,
                Boolean::class.javaPrimitiveType,
            )
            XposedBridge.hookMethod(bind, object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    val application = hostApplication ?: return
                    if (!RuntimeSettings.expandSearchHistory(application)) return
                    val history = param.args[0] as? List<*> ?: return
                    if (history.isEmpty()) return
                    val initialized = XposedHelpers.getAdditionalInstanceField(param.thisObject, HISTORY_STATE_KEY) == true
                    if (initialized && param.args[2] != true) return

                    expanded.setBoolean(param.thisObject, true)
                    param.args[2] = false
                    XposedHelpers.setAdditionalInstanceField(param.thisObject, HISTORY_STATE_KEY, true)
                }
            })
            log("default history expansion hooked ($className)")
        } catch (t: Throwable) {
            warn("history expansion hook failed ($className)", t)
        }
    }

    private fun extractGrpcMethodName(descriptor: Any?): String? {
        if (descriptor == null) return null
        descriptor.javaClass.methods.forEach { method ->
            if (method.parameterTypes.isNotEmpty() || method.returnType != String::class.java) return@forEach
            val value = runCatching { method.invoke(descriptor) as? String }.getOrNull()
            if (!value.isNullOrBlank() && value.contains('/')) return value
        }
        return descriptor.toString().takeIf { it.contains('/') }
    }

    private fun callSafely(receiver: Any?, methodName: String): Any? {
        if (receiver == null) return null
        return runCatching { XposedHelpers.callMethod(receiver, methodName) }.getOrNull()
    }

    private fun loadClass(name: String, classLoader: ClassLoader): Class<*> {
        return XposedHelpers.findClass(name, classLoader)
    }

    private fun log(message: String) {
        XposedBridge.log("BiliSearchUnlock: $message")
    }

    private fun warn(message: String, throwable: Throwable? = null) {
        if (throwable == null) {
            XposedBridge.log("BiliSearchUnlock: WARN $message")
        } else {
            XposedBridge.log("BiliSearchUnlock: WARN $message: $throwable")
        }
    }

    private fun logDebug(message: String) {
        XposedBridge.log("BiliSearchUnlock: $message")
    }

    private companion object {
        const val HOOK_INSTALL_DELAY_MS = 1_000L
        const val QUERY_VALIDITY_MS = 30_000L
        const val HANDOFF_COOLDOWN_MS = 3_000L
        const val REQUEST_SCOPE_KEY = "com.yn.bilisearchunlock.request_scope"
        const val HISTORY_STATE_KEY = "com.yn.bilisearchunlock.history_initialized"
        const val INTERNATIONAL_SEARCH_ACTIVITY =
            "com.bilibili.search.main.BiliMainSearchActivity"
        // The current international app is a mainline client. Keep the old
        // white-label package as a secondary compatibility target.
        val INTERNATIONAL_PACKAGES = listOf("com.bilibili.app.in", "com.bstar.intl")
    }
}
