# 宿舍点歌台

Kotlin 服务端、命令行客户端和自动化交付流程的 CA2 团队项目。首版只管理歌名、点歌人和播放顺序，核心是公平轮播。

## 当前状态

项目处于需求与接口设计阶段。15 项初始任务已进入 GitHub Issues，按成员、领域、状态和里程碑分类。

- [项目看板](https://github.com/users/WaterCat9/projects/1)
- [进度总览](https://github.com/WaterCat9/dorm-jukebox-ca2/issues/17)
- [任务列表](https://github.com/WaterCat9/dorm-jukebox-ca2/issues)
- [里程碑](https://github.com/WaterCat9/dorm-jukebox-ca2/milestones)
- [接口契约草案](docs/api-contract.md)
- [协作流程](CONTRIBUTING.md)

## 团队分工

| 成员 | 负责范围 |
| --- | --- |
| A | REST 服务、点歌与撤歌 API、SQLite、API 契约、持久化测试、仓库治理 |
| B | 公平轮播算法、队列查询与切歌接口、性能测量与优化 |
| C | Kotlin CLI、集成测试、CI/CD、质量门禁、标签发布 |

报告、联调和现场演示由三人共同完成。

## 首版范围

- 室友使用昵称点歌
- 查看待播放队列
- 撤回尚未播放的歌曲
- 使用 `next` 模拟一首歌播放结束
- 每人每轮播放一首，同一人的歌曲保持提交顺序
- 服务重启后保留队列与轮播进度

公平轮播示例：小林提交 `林1、林2、林3`，小周随后提交 `周1、周2`，播放顺序为：

```text
林1 → 周1 → 林2 → 周2 → 林3
```

## 技术方向

技术选型以接口契约确认后的团队决定为准。当前方案使用 Kotlin、Ktor、SQLite 和 Gradle Wrapper。CLI 与 REST 服务共享请求、响应和错误模型。

## 参与开发

开始任务前阅读 [CONTRIBUTING.md](CONTRIBUTING.md)。所有功能通过 Issue、功能分支、Pull Request 和评审进入 `main`。

```powershell
git clone git@github.com:WaterCat9/dorm-jukebox-ca2.git
cd dorm-jukebox-ca2
git switch main
git pull --ff-only
```
