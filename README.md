# LeeToDo

个人待办、截止日期和专注计时器。Windows 和 Android 共用离线界面，Android 提供原生桌面小组件。Windows Server 可选部署单用户同步服务。

## 客户端

- Windows x64 上完整解压 LeeToDo-Windows-x64.zip，运行 LeeToDo.exe。需要 Microsoft Edge WebView2 Runtime。用户资料保存在本机 LocalAppData 下的 LeeToDo 目录。
- Android 8.0 及以上手机、平板安装 LeeToDo.apk，使用较新版本的系统 WebView。旧版用户直接覆盖安装并打开一次应用，保留本机任务。长按桌面空白处，在小组件或插件列表中找到 LeeToDo 并拖到桌面。默认申请 4×4，实际尺寸取决于桌面网格，可长按调整。
- 小组件左列 Todo 紧凑显示普通待办，右列 DDL 显示任务和截止日期。在各列上下滑动可独立浏览。点圆圈完成，点列标题打开应用，点列头的「＋」在桌面弹窗添加。应用会直接读取手机上的小组件改动，无需连接服务器。已配对时还会请求系统后台同步，若系统限制后台任务，打开应用后会再次同步。
- 点「管理」选择任务，可批量完成或确认后批量删除。全选范围包括当前搜索结果中的已完成任务。点上下箭头可调整同组任务的先后顺序。排序菜单提供截止优先、最近修改、按名称和手动排序。排序仅在当前设备保存，手机小组件沿用手机端的排序。
- 在「我的清单」或「截止日期」右上角点「•••」，打开设置后选择「云同步」。手机和电脑可继续使用原有的同步服务。
- 设置日期默认按当天结束计算，勾选「指定具体时间」可精确到分钟。原有午夜任务保留 00:00。按天的截止日期用创建时本地日期的最后一毫秒保存，切换时区后按同一时刻换算。两端更新至 1.1 即可，服务端无需升级。
- 在「我的清单」直接添加待办。点「设日期」可加时间和备注。点任务文字可修改或删除，勾选后可在「已完成」中恢复。设置时间的任务自动进入「截止日期」。
- 番茄钟每轮专注 25 分钟，休息 5 分钟，手动开始下一阶段。正计时和 1–720 分钟倒计时支持暂停、继续、重置。进度按设备时间恢复，结束音请保持应用在前台并开启声音。专注进度只保存在当前设备。

## 在 Windows Server x64 上部署

1. 将 LeeToDo-Server-x64.zip 复制到服务器，完整解压到独立目录，例如 C:\LeeSync。请使用受支持的现代 Windows Server，建议 2022 或更新版本。应用自带 .NET 运行时。
2. 在服务器双击 LeeSync.exe。首次启动会创建 data 目录和配对文件 data\pair.txt。服务默认监听 TCP 18443。若需自定义端口，启动前设置环境变量 LEE_PORT。可用 LEE_HOST 指定公网 IP 或域名。
3. 在云服务器控制台的防火墙或安全组，以及 Windows Defender 防火墙的高级设置中，为 TCP 18443 添加允许入站规则。尽可能限制来源为自己的设备网络。无需转发其他服务端口。
4. 在服务器打开 data\pair.txt，复制整行，将 YOUR_SERVER_IP 替换为服务器公网 IP，其他内容保持不变。在每台设备的「云同步」粘贴替换后的整行，点「立即同步」。配对信息内含证书 SHA-256 指纹和访问密钥，不要上传、截图分享或粘贴到公共网站。通过可信私密渠道传到手机。
5. Windows 新增测试任务，手机点击立即同步，勾选任务后再同步，回到 Windows 复核。应用打开时每 30 秒同步一次，修改任务及恢复到前台时也会尝试同步。显示失败时核对端口、系统时间和配对信息。
6. 手动运行期间保留服务窗口，断开远程桌面即可，注销会终止普通进程。长期运行可在服务器「任务计划程序」创建任务，选择「不管用户是否登录都要运行」，触发器为「系统启动时」，操作为运行 C:\LeeSync\LeeSync.exe，起始目录 C:\LeeSync，取消默认的超时停止。使用具有目录读写权限的专用低权限账户。先关闭手动实例再启动计划任务。

只供一个人使用。同一配对信息的设备共享整个清单。传输使用 HTTPS 并由客户端核对服务器证书指纹。本地任务和配对信息以明文保存在应用资料中，限制目录访问并备份整个 data 目录。切换服务器前请确认本机数据可以合并到新服务器。断开仅移除本机配对信息。服务端按任务 ID 合并，时间戳较新的修改胜出，时间相同时按设备 ID 决定。请开启系统自动校时。删除后保留无正文的记录以防离线设备恢复旧数据。服务端任务文件上限约 4 MB。

## 构建和测试

在 Windows PowerShell 中，从项目根目录执行。需要 .NET 10 SDK、Node.js 22+、JDK 21、Android SDK Platform 35 和 Build Tools 35.0.0。

```powershell
dotnet publish windows -c Release -r win-x64 --self-contained -o dist/Windows
dotnet publish server -c Release -r win-x64 --self-contained -o dist/Server
./build-android.ps1 -Jdk $env:JAVA_HOME -Tools "$env:ANDROID_HOME\build-tools\35.0.0" -AndroidJar "$env:ANDROID_HOME\platforms\android-35\android.jar"
dotnet build server
npm install --prefix .build/ui-test --ignore-scripts jsdom@26
node --test tests/core.test.js tests/server.test.js tests/ui.test.js
```

Android 脚本首次生成 .build/LeeToDo.jks 和 .build/signing.secret。请单独安全备份这两个文件，以后使用同一签名升级。发布时不要打包 .build、运行过的服务目录或任何个人数据。

