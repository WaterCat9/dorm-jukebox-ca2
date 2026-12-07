# 团队协作流程

GitHub 是任务、代码、决定和进度的事实来源。聊天工具用于提醒，结论需要回到 Issue 或 Pull Request。

## Issue

每项工作先有 Issue。Issue 必须写清负责人、目标、验收条件和所属里程碑。

状态通过标签维护：

- `status:todo`：尚未开始
- `status:in-progress`：正在处理
- `status:in-review`：Pull Request 等待评审
- `status:blocked`：存在明确阻塞
- `status:done`：已经合并并完成验收

一项任务只指定一个主要负责人。需要多人协作时，在 Issue 中列出配合范围，不设置多个模糊负责人。

## 分支

从最新 `main` 创建短生命周期分支：

```powershell
git switch main
git pull --ff-only
git switch -c feat/a-song-request-api
```

命名约定：

```text
feat/a-song-request-api
feat/b-fair-queue
feat/c-cli-client
test/a-persistence
ci/c-quality-gate
docs/api-contract
fix/queue-empty-state
```

## Pull Request

PR 描述至少包含：

```markdown
## 变更
说明实现了什么。

## 验证
列出执行过的构建、测试和分析命令。

## 风险
说明状态码、数据库结构或共享模型是否发生变化。

Closes #3
```

进入评审前运行统一检查：

```powershell
./gradlew build
```

PR 合并条件：

- 至少一名其他成员批准
- CI 质量门禁通过
- 所有评审对话已解决
- 分支已同步最新 `main`
- 使用 Squash Merge，提交信息说明用户可观察到的变化

## 接口变更

接口路径、字段、状态码和错误格式由 A 维护，B、C 必须在变更 Issue 中确认。不得只修改代码而遗漏 `docs/api-contract.md`。

## 进度同步

每天更新 Issue 或 Draft PR，不依赖口头同步。

- 开始任务：添加 `status:in-progress`，移除 `status:todo`
- 提交 Draft PR：添加 `status:in-review`
- 发现问题：补充复现命令、错误日志和需要的协助
- 合并完成：关闭 Issue，添加 `status:done`
- 每周：在对应 Issue 评论中记录完成项、决定、阻塞和下周安排

## 里程碑

```text
M1 API 契约冻结
M2 服务与持久化
M3 队列与 CLI 集成
M4 CI/CD 质量门禁
M5 版本化发布与报告
```

当前关键路径是 M1。接口未冻结前，B 使用测试数据实现算法，C 按契约样例实现 CLI，避免等待服务端全部完成。

## 提交检查

以下内容不得进入仓库：

- SQLite 数据库文件
- `build/`、`.gradle/` 和 IDE 本机配置
- API 密钥、访问令牌和 `.env`
- 构建产物、PDF 临时渲染文件和下载包
