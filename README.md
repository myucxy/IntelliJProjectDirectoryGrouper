# IntelliJ Project Directory Grouper

## 中文

Project Directory Grouper 是一个 IntelliJ Platform 插件，用项目的直接父目录整理最近项目，同时保留 IntelliJ 原有的项目动作、打开行为和欢迎页项目组。

### 当前功能

- 在 `文件 | 最近的项目` 中保留原生入口，将同一父目录的项目按标题分区平铺显示。
- 在主工具栏项目微件中，将同一父目录的项目放在一个平铺分区内，不需要进入二级菜单。
- 两个入口都优先显示有已打开项目的目录组，各自按组名升序排列，“其他”始终在最近项目列表的最后。
- 微件分区使用加粗组名和连续细边框。每个目录的颜色在重排后保持一致，搜索时组名和边框跟随可见项目。
- 没有同目录项目的单项集中显示在中性灰色的“其他”分区。
- 微件保留项目图标、项目名、提供方路径、项目路径和 Git 分支，并支持按这些内容搜索；Git 分支按原有样式带分支图标独立成行显示。
- IntelliJ 未提供 Git 分支时，可在后台自动读取并缓存 `.git/HEAD`；该功能默认开启，可在插件设置中独立关闭，且不会执行 Git 命令。
- 微件将“打开的项目”放在同一个灰色边框内，同一父目录下的项目相邻显示。更新提示和微件工具动作保留原有行为。
- 欢迎页的“按目录”标签位于“项目”旁边，显示可搜索、可展开的最近项目组。双击项目或选中后按 Enter 打开。原生“项目”页也会拦截从组标题按下、在项目行抬起的误打开。
- 在“按目录”中，组标题右侧的“打开全部”会逐个在新窗口打开本组项目。按住 Ctrl（macOS 上用 ⌘）点击项目或在项目行按空格可多选，再点击“打开所选”。跨组选中时，按钮显示在列表底部。批量打开会跳过已打开的项目。
- 主工具栏也可在组标题右侧批量打开。搜索后，“打开匹配”只打开当前组中可见的项目。按 Ctrl／⌘ 多选后，用“打开所选”打开。跨组选中时按钮在列表底部。“文件 → 最近的项目”在各目录组下提供“打开全部”，并可通过“选择并打开项目…”跨组多选。
- 可在 `设置 | 工具 | 项目目录分组` 中分别开关菜单分组、缺失分支回读和欢迎页标签。欢迎页标签默认显示，重新打开欢迎页后应用设置。
- 关闭后恢复平台原始项目列表；遇到平台链接兼容错误时自动回退到原生列表。
- 不递归扫描磁盘、不修改项目文件；可选分支回读只检查项目上级目录的 `.git` 标记和 `HEAD`，也不会新增、删除或移动欢迎页中的项目组。

[查看功能示意图](#feature-gallery)

### 安装与使用

1. 从 [GitHub Releases](https://github.com/myucxy/IntelliJProjectDirectoryGrouper/releases) 下载插件 ZIP，或执行下方构建命令，在 `build/distributions/` 中取得 ZIP。
2. 在 IntelliJ IDEA 中打开 `设置 | 插件`，点击齿轮按钮并选择“从磁盘安装插件”，然后选择插件 ZIP。
3. 安装后可直接打开 `文件 | 最近的项目` 或主工具栏项目微件查看分组效果。
4. 在 `设置 | 工具 | 项目目录分组` 中配置项目分组、缺失 Git 分支回读和欢迎页标签。

## English

Project Directory Grouper organizes recent IntelliJ Platform projects by their direct parent directory while preserving the platform's project actions, opening behavior, and Welcome Screen groups.

### Current Features

- In `File | Recent Projects`, the native entry is preserved while projects sharing a parent directory appear in flat titled sections.
- In the main toolbar project widget, projects sharing a parent directory appear in a flat section without a secondary menu.
- Both entry points show directory groups with open projects first. Each set is sorted by group name, with `Other` at the end of the recent projects list.
- Widget sections use bold labels embedded in thin borders. Each directory keeps its color when reordered, and labels and borders follow the visible projects during search.
- Projects without a matching sibling are collected under the neutral gray `Other` section.
- Project icons, names, provider paths, project paths, and Git branches remain visible and searchable. The Git branch keeps its original icon and separate detail line.
- When IntelliJ provides no Git branch, an optional background fallback reads and caches `.git/HEAD`. It is enabled by default, can be disabled independently, and never runs a Git command.
- The widget shows open projects in a single gray frame, with projects that share a parent directory next to each other. Update notices and widget tool actions retain their platform behavior.
- The Welcome Screen's By Directory tab sits next to Projects and shows searchable, expandable groups. Double-click a project or press Enter to open it. The built-in Projects tab also guards against an accidental open when a click starts on a group and ends over a project.
- In By Directory, use Open All on a group header to open its projects in separate windows. Ctrl-click (⌘-click on macOS) or press Space on project rows to select specific projects. Open Selected appears at the bottom when the selection spans groups. Already open projects are skipped.
- The toolbar also has group buttons. After searching, Open Matches opens the visible projects in that group. Ctrl-click or ⌘-click to select items, then use Open Selected. The button appears at the bottom for cross-group selections. In File > Recent Projects, each directory group has Open All, and Choose Projects to Open supports selection across groups.
- Menu grouping, missing-branch fallback, and the Welcome Screen tab have separate switches under `Settings | Tools | Project Directory Grouper`. The tab is enabled by default, and the setting takes effect when the Welcome Screen is reopened.
- Disabling grouping restores the platform lists; platform linkage failures automatically fall back to native behavior.
- The plugin does not recursively scan disks or modify project files. Optional branch fallback only checks `.git` markers and `HEAD` above each project, and does not add, remove, or move Welcome Screen groups.

### Installation And Usage

1. Download the plugin ZIP from [GitHub Releases](https://github.com/myucxy/IntelliJProjectDirectoryGrouper/releases), or run the build command below to create it in `build/distributions/`.
2. In IntelliJ IDEA, open `Settings | Plugins`, click the gear button, choose `Install Plugin from Disk`, and select the plugin ZIP.
3. Open `File | Recent Projects` or the main toolbar project widget to use the grouped project list.
4. Configure grouping, missing Git branch fallback, and the Welcome Screen tab under `Settings | Tools | Project Directory Grouper`.

## Feature Gallery

### 目录分组 / Directory grouping

![功能示意图。工具栏的已打开项目集中在灰色边框内，同目录的项目相邻显示。两个入口都将 atlas 组排在 arcade 组之前，其他在末尾。 Feature illustration showing open projects in one gray frame, atlas before arcade, and Other last.](docs/images/directory-groups.png)

### 组内搜索 / Search within the project picker

![功能示意图。按 Git 分支搜索后，唯一匹配的项目仍显示 atlas 组名和完整边框。 Feature illustration showing the atlas label and full border around a single search result.](docs/images/filtered-projects.png)

### 插件设置 / Plugin settings

![功能示意图。三个独立复选框分别控制目录分组、Git 分支回读和欢迎页标签。 Feature illustration showing separate checkboxes for grouping, Git branch fallback, and the Welcome Screen tab.](docs/images/grouping-settings.png)

## Compatibility

| Field | Value |
| --- | --- |
| Plugin ID | `dev.projectgroups.directory-grouper` |
| Language | Kotlin |
| Platform dependency | `com.intellij.modules.platform` |
| Supported builds | `242` through `262.*` |
| Verified target | IntelliJ IDEA Ultimate `IU-262.8665.258` |

## Documentation

The following documents include design history and later-stage plans; they are not a list of currently implemented features.

| Document | Purpose |
| --- | --- |
| [01-product-requirements.md](docs/01-product-requirements.md) | Product scope, requirements, and acceptance criteria |
| [02-grouping-and-ux.md](docs/02-grouping-and-ux.md) | Grouping, ordering, naming, and interaction design |
| [03-technical-design.md](docs/03-technical-design.md) | IntelliJ Platform architecture and compatibility strategy |
| [04-implementation-plan.md](docs/04-implementation-plan.md) | Staged implementation plan |
| [05-test-plan.md](docs/05-test-plan.md) | Unit, integration, compatibility, and manual test matrix |
| [06-platform-research.md](docs/06-platform-research.md) | Verified platform behavior and risks |
| [07-p0-compatibility-results.md](docs/07-p0-compatibility-results.md) | Compatibility results for target builds |
| [AI_IMPLEMENTATION.md](AI_IMPLEMENTATION.md) | AI implementation notes |

## Build And Verification

The project uses Gradle Wrapper 9.6.1. Pass a local IDE installation when validating a target build:

```powershell
$env:JAVA_HOME = 'C:\path\to\IntelliJ IDEA\jbr'
.\gradlew.bat test buildPlugin verifyPluginStructure verifyPlugin '-PlocalPlatformPath=C:\path\to\IntelliJ IDEA'
```

The build targets JVM 21 bytecode. The configured Kotlin toolchain requires a local JDK 25 installation.

The compatibility layer uses a small set of IntelliJ internal APIs to obtain raw recent-project actions and native project presentation data such as paths and Git branches. These calls are centralized behind native fallbacks. `verifyPlugin` requires the generated internal-API report to match an exact allowlist, so any added or changed internal usage fails verification.

## GitHub 发布 / GitHub Releases

在包含发布流程的提交上推送版本标签即可发布。例如 `v0.1.1` 创建正式 Release，`v0.1.1-preview.1` 创建预览版。也支持大写 `V` 前缀。

Push a version tag on a commit containing the release workflow. For example, `v0.1.1` creates a regular release and `v0.1.1-preview.1` creates a prerelease. Uppercase `V` is also supported.

```sh
git tag v0.1.1
git push origin v0.1.1
```

GitHub Actions 从标签读取插件版本，测试并验证通过后，将 `IntelliJProjectDirectoryGrouper-<version>.zip` 上传为 Release 附件。

GitHub Actions derives the plugin version from the tag and attaches `IntelliJProjectDirectoryGrouper-<version>.zip` to the release after the tests and verification pass.
