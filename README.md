# 红果追剧

红果追剧是面向 Halo 2.28 的非官方追剧记录插件。每个站点可绑定一个红果短剧账号，同步追剧、收藏和预约，查看公开热榜，在 Halo 写评价并按栏目选择是否公开。插件不提供视频播放或下载。

## 免责声明

**「红果追剧」是由 webjing 独立开发的非官方 Halo 插件，与红果短剧运营方无隶属、合作或代言关系。** 红果短剧平台的运营、服务规则及平台内容的发布与审核均与插件开发者无关。

- **内容与版权**　插件从第三方平台获取剧名、剧照、剧情简介和榜单数据。相关内容及商标的权利归各自权利人所有。本插件的开源许可证不授予这些内容或商标的使用权。
- **账号与公开范围**　请仅绑定本人所有或已获授权的账号。扫码登录不代表获得公开传播相关内容的许可。个人资料、追剧、收藏、预约和评价默认不公开。站长开启公开展示前，应确认已取得必要授权，并对本站发布的内容负责。
- **用户评价**　用户在 Halo 中撰写的评价仅代表作者个人观点，与插件开发者无关。
- **服务可用性**　扫码登录和数据同步依赖红果短剧 App 及第三方服务。平台接口调整、登录状态失效或图片链接过期，可能导致登录失败、同步不完整或剧照无法显示。

绑定账号前，请阅读下方的「隐私说明」。本站会保存登录凭据和追剧记录，你可以随时关闭公开展示或断开连接。

## 功能

- 后台扫码连接本站唯一红果账号，凭据仅保存在 Halo `Secret` 中。
- 手动同步和后台定时同步追剧、收藏、已上线预约、待上线预约。
- 使用 Halo 原生 `HongguoSnapshot` Extension 保存账号资料、剧库和本地评价。
- 录入、修改、删除个人短剧评价，评分范围为 1 到 5 星。
- 分别控制个人资料、追剧、收藏、预约、评价是否公开，默认全部仅后台可见。
- Console 管理页集中完成扫码登录、账号更换、立即同步、公开范围设置、评价管理、热榜查看以及断开账号。
- 提供主题 Finder、Thymeleaf 模板片段、Console REST API 和匿名公开 REST API。
- 抓取红果官网公开热榜，支持综合、真人剧、漫剧、AI 剧四个榜单，服务端缓存 60 秒。

## 隐私说明

### 本站保存的数据

| 数据 | 用途 | 保存位置与期限 |
| --- | --- | --- |
| 扫码请求标识、二维码相关登录状态 | 完成本次登录 | Halo 服务进程内存。二维码按上游到期时间失效，后台尝试最长有效 10 分钟，确认、替换或检查过期时释放 |
| 登录 Cookie、设备和安装标识、设备配置 | 登录后识别设备、读取账号数据及定时同步 | Halo 数据库中的 Secret，换绑时替换，断开连接时删除。插件当前没有对凭据另行加密，需严格限制数据库、备份和 Secret 访问 |
| 账号标识、昵称、头像地址、短剧资料、追剧进度、收藏、预约、同步时间和公开选项 | 后台查看及按选择展示 | Halo 数据库中的 HongguoSnapshot，随同步更新，断开连接时删除 |
| 站长填写的剧名、封面地址、评分、评价内容及更新时间 | 本站评价管理和可选公开展示 | 存入同一快照，保留到删除评价或断开连接。换绑其他账号会保留评价并关闭全部公开选项 |

### 外部请求

- 站点服务器向 hongguoduanju.com 请求登录二维码、检查扫码状态并读取账号资料。查询公开热榜和剧集详情时会发送榜单、页码或剧集编号。补充缺失的剧名和封面也会查询公开详情。
- 站点服务器向 log5-applog-lf.fqnovel.com 注册设备，发送插件生成的设备标识、机型、系统版本、分辨率、语言和客户端版本等设备配置，接收设备和安装标识。
- 站点服务器向 api5-normal-sinfonlinea.fqnovel.com 发送登录态、设备标识及查询参数，读取账号资料、追剧、收藏、预约和剧集信息。站长在 Halo 填写的评价不会同步回红果。
- 访问者浏览带有头像、封面的页面时，浏览器会直接请求对应的图片服务器。图片服务方可以接收访问者 IP、浏览器请求头和图片地址。手动填写的封面地址也会被请求。第三方对请求记录的保存和处理适用其自身规则。

插件没有另设开发者遥测、广告追踪或用户行为统计服务。站点及反向代理可能自行记录请求路径和查询参数，请限制日志访问并按需脱敏。公开热榜在服务器内存缓存 60 秒，自动补齐的剧集资料可在内存缓存 30 分钟。缓存到期不等于清除已同步快照。

### 可见范围及退出方式

1. 后台只读角色可以查看未公开的数据，管理角色还可更换账号、同步、编辑评价、修改公开范围和断开连接。公开热榜无需登录即可访问。
2. 「内容 → 红果追剧 → 设置」可分别开启或关闭个人资料、追剧、收藏、预约、评价。默认全部关闭。保存后，相应栏目可通过主题页面、Finder 和匿名 API 读取，可能包含进度、时间和评价正文。关闭个人资料会隐藏昵称、头像和最近同步时间，其他开关仍独立生效。
3. 在插件设置的「自动同步」中可关闭定时任务。手动同步和页面查询仍可能请求外部服务。关闭公开范围不会删除本站数据，已被他人保存的内容也不会自动收回。
4. 需要导出时，有后台查看权限的人员可在登录后将 GET /apis/console.api.hongguo.webjing.com/v1alpha1/hongguo-account 的 JSON 响应保存到受保护的位置。该接口不导出登录凭据。
5. 在「评价」中可单独删除评价。彻底清理本站连接时，请在卸载前点击「断开连接」并确认删除。此操作会删除本站登录凭据、同步快照和本地评价，不会删除红果平台上的记录或自动撤销平台会话。需要撤销平台会话时，请使用红果提供的账号安全功能。
6. 禁用或卸载插件不会主动清除上述持久化数据。站点备份和日志按站长制定的保留策略处理。涉及本站数据的查询、导出或删除，请联系使用该插件的站点管理员。

## 数据模型

插件不使用外部数据库，抓取结果直接存储在 Halo 自身的数据模型中：

- `hongguo.webjing.com/v1alpha1` 的 `HongguoSnapshot`：每个 Halo 站点仅保存一份账号展示信息、追剧、收藏、预约、评价、同步时间和公开开关。
- Halo `Secret`：保存官网 Cookie、设备标识和设备配置等敏感凭据，资源名使用固定站点账号标识。
- `HongguoSnapshot.metadata.name` 和 `Secret.metadata.name` 均为固定资源名；公开接口只暴露其中的 40 位不透明 ID。

升级或迁移前请使用 Halo 的备份功能保存站点数据，确认备份涵盖插件资源和设置，限制备份访问，并先在隔离环境验证恢复。当前版本沿用原有资源名和存储结构，不提供独立导入功能。迁移后请核对公开开关、剧库和评价，登录失效时重新扫码。

插件卸载不会主动删除 Halo Extension 和 Secret。需要彻底清理时，请在卸载前于 Console 管理页断开红果账号。若已经卸载，可重新安装兼容版本后再断开。

## 安装与验证

1. 在 Halo 2.28 后台安装并启用插件。使用管理员或已授予管理权限的用户进入「内容 → 红果追剧」，点击「访问前台」，确认未公开时显示空状态。
2. 使用有授权的测试账号在红果短剧 App 扫码确认，等待同步结束。检查追剧、收藏、预约，切换列表、卡片和分页，点击有有效编号的短剧查看详情。评价只保存在本站。
3. 在「设置」中只公开一个栏目，保存后以未登录身份访问 /hongguo-drama 和公开 API，核对其他栏目及个人资料未公开。关闭该栏目并复查。
4. 在专用测试站点验证换绑和断开。换绑会替换原账号剧库、保留本地评价并关闭全部公开选项。断开连接还会删除本地评价，请先按需导出。

## 控制台剧库

控制台页头的「访问前台」会在新标签打开 /hongguo-drama。该页面复用当前主题布局，只展示已经开启公开范围的栏目，未公开时显示空状态。

在「内容 → 红果追剧」中，点击账号栏的「设置」打开公开范围抽屉。修改后点击「保存公开范围」才会生效，取消会丢弃本次修改。只读用户可以查看设置。

追剧、收藏、预约和评价按本站已同步的数据分页，默认每页 12 条，可切换为 24 或 48 条。追剧沿用红果云端最近 50 条记录的同步范围。预约先展示待上线，再展示已上线。热榜使用红果官网的分页。卡片和列表共用同一页数据，栏目、视图、页码、每页条数和榜单通过 URL 参数保留。

同步时优先使用红果列表、批量详情和同一账号已保存的剧集资料。遇到缺失的剧名、封面或即将过期的图片，插件会使用剧集编号匿名查询红果官网公开详情，校验编号后补齐。控制台按当前页加载，升级后可以直接查看旧记录。手动同步最多新查 12 部，启用自动同步后也会在两次同步之间按分钟分批补齐并保存。官网不可用时保留已有内容，未获取到的资料暂时显示占位。

## 定时同步

插件设置中的「自动同步」分组提供以下配置：

| 配置 | 默认值 | 说明 |
| --- | --- | --- |
| 启用定时同步 | 开启 | 关闭后仅保留后台手动同步 |
| 同步间隔（分钟） | 360 | 可设置 15 分钟到 7 天 |

调度器每 60 秒检查一次本站唯一账号是否到期。手动同步与定时同步会复用同一个进行中的任务，失败后会短暂退避，避免对上游接口形成并发压力。

## REST API

### Console

前缀：`/apis/console.api.hongguo.webjing.com/v1alpha1`

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/hongguo-account` | 获取本站账号连接状态与快照 |
| `GET` | `/hongguo-account/library?section=history&page=1&size=12` | 按栏目获取当前页、栏目总数和已评价剧集编号 |
| GET | /hongguo-account/series?seriesId=... | 读取红果官网公开的单部短剧详情 |
| `POST` | `/hongguo-account/qr` | 获取扫码登录二维码 |
| `GET` | `/hongguo-account/qr?attemptId=...` | 轮询扫码状态 |
| `POST` | `/hongguo-account/sync` | 立即同步账号 |
| `PUT` | `/hongguo-account/visibility` | 修改公开范围 |
| `PUT` | `/hongguo-account/reviews` | 新增或修改评价 |
| `DELETE` | `/hongguo-account/reviews?seriesId=...` | 删除评价 |
| `GET` | `/hongguo-account/rankings?board=all&page=1` | 获取公开热榜 |
| `DELETE` | `/hongguo-account` | 断开账号并删除凭据和快照 |

分页接口的 `section` 支持 `history`、`favorites`、`reservations`、`reviews`。`rankings` 只返回账号及栏目统计，热榜内容由独立接口提供。页码从 1 开始，超出末页自动回退，每页允许 1 至 48 条。返回的 `snapshot` 只含当前栏目这一页的记录。

### 匿名公开接口

前缀：`/apis/api.hongguo.webjing.com/v1alpha1`

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/hongguo-dramas` | 本站账号至少开启一个公开栏目时返回该快照 |
| `GET` | `/hongguo-dramas/{publicId}` | 获取单个公开快照 |
| `GET` | `/hongguo-rankings?board=all&page=1` | 获取红果公开热榜 |

未开启对应开关的栏目会返回空列表；未开启个人资料时，公开接口返回「匿名用户」且不返回头像。

## Finder API

主题或其它插件可注入 `HongguoDramaFinder`，Bean 名称为 `hongguoDramaFinder`：

```java
public interface HongguoDramaFinder {
    Flux<HongguoPublicDramaView> publicDramas();
    Mono<HongguoPublicDramaView> publicDrama(String publicId);
    Mono<HongguoRankingView> rankings(String board, int page);
}
```

`board` 支持 `all`、`real`、`comic`、`ai`，`page` 范围为 1 到 100。

## 主题模板

前台页面 `/hongguo-drama` 遵循 [Halo 页面布局契约](https://docs.halo.run/developer-guide/theme/page-layout)。插件向 `layout :: html(head, content)` 传入页面标题、样式和追剧正文。主题负责导航、主容器、页脚和明暗配色。主题缺少布局或片段签名不符合契约时，Halo 会使用内置回退布局。

主题开发者可以在 `templates/layout.html` 中提供 `html(head, content)` 片段。请仅在 `head` 为空时输出默认标题，正文中插入一次传入的 `content`，并保留 `<halo:footer />`。新增布局后若仍看到回退页面，请先在 Halo 后台刷新该主题的模板缓存。

如需完全自定义追剧页，可在主题中提供 `templates/hongguo-drama-page.html`。该页面的 `_templateId` 为 `plugin:plugin-hongguo-drama:hongguo-drama`，模型变量 `hongguoPublicDramas` 只包含公开数据，未开启公开选项时为空列表。

插件提供 `templates/hongguo-drama.html`，包含以下 Thymeleaf 片段：

```html
<th:block th:replace="~{plugin:plugin-hongguo-drama:hongguo-drama :: styles}" />
<th:block th:replace="~{plugin:plugin-hongguo-drama:hongguo-drama :: publicDramas}" />
<th:block th:replace="~{plugin:plugin-hongguo-drama:hongguo-drama :: scripts}" />
<th:block th:replace="~{plugin:plugin-hongguo-drama:hongguo-drama :: rankings}" />
<th:block th:replace="~{plugin:plugin-hongguo-drama:hongguo-drama :: publicDrama('公开ID')}" />
```

使用 publicDramas 片段时，请紧接其后引入 scripts 片段以启用栏目和剧名筛选。在页面 `<head>` 中引入一次 `styles` 片段，再按需引入内容片段。样式片段提供基础响应式样式，主题可以覆盖 `.hg-drama-*` 类名以匹配现有视觉体系。

## 权限

插件提供三个角色模板：

- `role-template-hongguo-drama-public`：匿名用户只能读取明确公开的快照和热榜。
- `role-template-hongguo-drama-console-view`：Console 只读入口，UI 权限为 `plugin:hongguo-drama:view`。
- `role-template-hongguo-drama-console-manage`：Console 管理能力，UI 权限为 `plugin:hongguo-drama:manage`。

## 开发

要求 Java 21、Node.js 22.12+ 和 pnpm。

```bash
sh ./gradlew haloServer
pnpm --dir ui dev
pnpm --dir ui build
sh ./gradlew test
sh ./gradlew build
```

服务端 API 或响应模型发生变更后，先保持 `sh ./gradlew haloServer` 运行，再在另一个终端重新生成
OpenAPI 文档与前端 TypeScript 客户端：

```bash
sh ./gradlew generateApiClient
```

生成结果位于 `api-docs/openapi/v3_0/hongguoDramaApi.json` 和 `ui/src/api/generated`。前端请求入口为 ui/src/api/hongguo.ts。短剧详情暂由 Halo axiosInstance 直接请求，其余接口使用生成的客户端。生成前请确认服务已启用当前版本且分组文档包含 GetHongguoSeriesDetail。

开发服务器端口为 `5060`，Halo 版本固定为 `2.28.0`。

## 验证边界

后端构建、协议签名、解析器、存储模型、定时同步和公开数据边界均通过本地自动化测试验证。红果官网扫码登录及个人 App 接口依赖真实账号和上游服务，仓库内不包含真实凭据，不能仅凭本地单元测试声称完整登录链路已经端到端跑通。

## 许可证

[GPL-3.0](https://github.com/wenjing-xin/plugin-hongguo-drama?tab=GPL-3.0-1-ov-file) © webjing
