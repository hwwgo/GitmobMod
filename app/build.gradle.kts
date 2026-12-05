plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.gitmob.android"
    compileSdk = 36
    ndkVersion = "29.0.14206865"
    
    defaultConfig {
        applicationId = "com.gitmobmod.android"
        minSdk = 26
        targetSdk = 36
        // versionName 由 CI 通过 VERSION_NAME 环境变量注入（tag 触发时 = tag，如 1.2.3）
        // versionCode 由 CI 通过 VERSION_CODE 环境变量注入（= github.run_number，自动递增）
        // 本地开发回退默认值：与已发布正式版保持一致，单调递增以便覆盖升级
        // （v1.7.9 / v1.7.10 默认回退均为 1，修复版 v1.7.11 取 3）
        versionCode = System.getenv("VERSION_CODE")?.toIntOrNull() ?: 3
        versionName = System.getenv("VERSION_NAME") ?: "1.7.11-mod"
        // OAuth 凭据：CI 通过环境变量注入，本地开发时回退占位符
        val oauthClientId  = System.getenv("OAUTH_CLIENT_ID")  ?: "Ov23liP9mC2HXALHsFpk"
        val oauthCallback  = System.getenv("OAUTH_CALLBACK_URL") ?: "https://gitmob.16618888.xyz"
        buildConfigField("String", "GITHUB_CLIENT_ID",  "\"$oauthClientId\"")
        buildConfigField("String", "OAUTH_REDIRECT_URI", "\"$oauthCallback/callback\"")
        manifestPlaceholders["appScheme"] = "gitmob"
        manifestPlaceholders["appHost"] = "oauth"
    }
    signingConfigs {
        create("release") {
            val signingPropsFile = rootProject.file("signing/signing.properties")
            if (signingPropsFile.exists()) {
                val props = signingPropsFile.readLines()
                    .filter { it.contains('=') && !it.startsWith('#') }
                    .associate {
                        val (k, v) = it.split("=", limit = 2)
                        k.trim() to v.trim()
                    }
                storeFile = rootProject.file(props.getOrDefault("KEYSTORE_PATH", "signing/release-key.jks"))
                storePassword = props.getOrDefault("KEYSTORE_PASSWORD", "")
                keyAlias = props.getOrDefault("KEY_ALIAS", "")
                keyPassword = props.getOrDefault("KEY_PASSWORD", "")
            } else {
                storeFile = System.getenv("KEYSTORE_PATH")?.let { rootProject.file(it) }
                storePassword = System.getenv("KEYSTORE_PASSWORD") ?: ""
                keyAlias = System.getenv("KEY_ALIAS") ?: ""
                keyPassword = System.getenv("KEY_PASSWORD") ?: ""
            }
            enableV1Signing = true
            enableV3Signing = true
        }
        // 自定义构建：若仓库内存在固定签名文件（由 CI 首次构建生成并提交），
        // 则 debug 包也使用它，保证每次构建签名一致、可直接覆盖安装。
        val personalKeystore = rootProject.file("signing/personal.jks")
        if (personalKeystore.exists()) {
            create("personal") {
                storeFile = personalKeystore
                storePassword = "gitmobmod"
                keyAlias = "gitmobmod"
                keyPassword = "gitmobmod"
                enableV1Signing = true
                enableV3Signing = true
            }
        }
    }
    val customSigning = signingConfigs.findByName("personal")

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
        }
        // 日常安装 / CI 产物。名字仍叫 debug（包名、签名、不混淆都保持不变），
        // 但关掉 debuggable：
        //   debuggable=true 时 dex2oat 用 quicken 过滤器、JIT 也不做优化，
        //   等于整个应用以解释模式跑，列表一屏几百个节点就会稳定掉帧；
        //   关掉之后 ART 走 AOT/JIT，帧时间接近 release。
        // 需要断点调试时用 dev 变体（见下）。
        debug {
            // 自定义构建：包名固定为 com.gitmobmod.android（不加 .debug 后缀）
            customSigning?.let { signingConfig = it }
            isDebuggable = false
            isJniDebuggable = false
            isCrunchPngs = true
        }
        // 只在需要单步调试时用：assembleDev。其他一切与 debug 相同，
        // 唯一区别是保留 debuggable=true（所以会慢，不要拿它当日常安装包）。
        create("dev") {
            initWith(getByName("debug"))
            isDebuggable = true
            isJniDebuggable = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    lint {
        // lifecycle 2.8.x 内置的 NonNullableMutableLiveDataDetector 与 Kotlin 2.2.0
        // Analysis API 不兼容（KaCallableMemberCall class→interface 变化），导致 lintVital 崩溃
        disable += "NullSafeMutableLiveData"
        // R8 metadata 警告：Kotlin 版本 > R8 内置版本，属于已知警告，不影响运行时正确性
        abortOnError = false
    }
    // JGit 和 Flexmark 带有 META-INF 签名文件，需要排除以避免打包冲突
    packaging {
        resources {
            excludes += setOf(
                "META-INF/LICENSE",
                "META-INF/LICENSE.md",
                "META-INF/LICENSE.txt",
                "META-INF/NOTICE",
                "META-INF/NOTICE.md",
                "META-INF/NOTICE.txt",
                "META-INF/DEPENDENCIES",
                "META-INF/services/org.eclipse.jgit.*",
                "META-INF/LICENSE-LGPL-2.1.txt",
                "META-INF/LICENSE-LGPL-3.txt",
                "META-INF/LICENSE-W3C-TEST",
                "mozilla/public-suffix-list.txt",
                "OSGI-INF/l10n/plugin.properties",
                // 去掉所有依赖的 .version 标记文件
                "META-INF/*.version",
                "META-INF/**/*.version",
                // 去掉 Kotlin 模块元数据
                "META-INF/*.kotlin_module",
                "META-INF/**/*.kotlin_module",
                // 去掉所有依赖的 LICENSE 文件
                "META-INF/**/LICENSE.txt",
                "META-INF/FastDoubleParser-*",
                "META-INF/**/FastDoubleParser-*",
                // 去掉调试和版本控制信息
                "DebugProbesKt.bin",
                "META-INF/version-control-info.textproto",
                "META-INF/com/android/build/gradle/app-metadata.properties",
                "META-INF/com/**",
                // 去掉 JGit 签名文件
                "META-INF/jgit*",
                "META-INF/org.eclipse.jgit*",
                "META-INF/thirdparty-LICENSE",
                // 去掉 Kotlin builtins
                "kotlin/*.kotlin_builtins",
                "kotlin/**/*.kotlin_builtins",
                // 只排除 Flexmark 的 Maven 元数据。不能按 "com/vladsch/flexmark/**/*.properties" 全排：
                // 其中的 entities.properties 是渲染 HTML 实体所必需的运行时数据（Html5Entities 静态初始化时
                // 用 getResourceAsStream 读取），删掉会导致 Html5Entities/Escaping 静态初始化抛
                // IllegalStateException，包装成 ExceptionInInitializerError 崩溃
                "META-INF/maven/com.vladsch.flexmark/**",
                // 去掉 Apache HTTP 版本属性
                "org/apache/http/**",
            )
        }
    }
}

// Compose 编译器：这两项默认只在调试工具（Layout Inspector / systrace）里有意义，
// 却会让每个 composable 多带一份源码位置与 trace 记录。关掉以减少 debug 包开销。
composeCompiler {
    includeSourceInformation = false
    includeTraceMarkers = false
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    implementation(libs.androidx.browser)
    implementation(libs.androidx.splashscreen)
    implementation(libs.material)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp.logging)
    implementation(libs.gson)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.coil.svg)
    implementation(libs.kotlinx.coroutines.android)
    // 自定义构建：已移除“本地仓库”功能，不再依赖 JGit（体积更小）
    // Jackson YAML：用于解析 GitHub Actions workflow YAML 文件
    implementation(libs.jackson.dataformat.yaml)
    implementation(libs.jackson.module.kotlin)
    // Markdown 渲染：Flexmark + WebView + github-markdown-css
    // 只使用核心和 autolink 扩展，移除不必要的 PDF 等功能以减小 APK 体积
    implementation("com.vladsch.flexmark:flexmark-ext-autolink:0.64.8")
    // Sora Editor：原生代码编辑器，替代 BasicTextField，解决大文件卡顿问题
    implementation(platform(libs.sora.editor.bom))
    implementation(libs.sora.editor)
    // 拖拽排序：用于收藏夹分组和仓库列表的编辑模式拖拽
    implementation(libs.reorderable)
    debugImplementation(libs.androidx.ui.tooling)
}
