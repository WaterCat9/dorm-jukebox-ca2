# REST API 契约草案

状态：待 Issue [#2](https://github.com/WaterCat9/dorm-jukebox-ca2/issues/2) 完成三人确认。确认后，本文件中的路径、字段、状态码和错误结构才视为冻结。

## 通用模型

点歌状态：

```text
PENDING
PLAYING
PLAYED
REMOVED
```

错误响应：

```json
{
  "code": "VALIDATION_ERROR",
  "message": "Song title must not be blank",
  "details": {
    "field": "songTitle"
  }
}
```

`details` 可选。`message` 面向开发和排查，CLI 根据 `code` 决定用户提示。

## 新增点歌

```http
POST /api/requests
Content-Type: application/json
```

```json
{
  "nickname": "小林",
  "songTitle": "晴天"
}
```

成功响应：

```http
201 Created
```

```json
{
  "id": "req-001",
  "nickname": "小林",
  "songTitle": "晴天",
  "status": "PENDING",
  "requestOrder": 1,
  "createdAt": "2026-12-07T10:30:00Z"
}
```

约束：

- `nickname` 去除首尾空白后不能为空，最长 30 个字符
- `songTitle` 去除首尾空白后不能为空，最长 100 个字符
- `requestOrder` 由服务端生成，范围 `1..9999`
- `id` 由服务端生成，客户端不得提交

## 撤回点歌

```http
DELETE /api/requests/{id}
```

只有 `PENDING` 请求可以撤回。

```http
204 No Content
```

失败条件：

- 请求不存在：`404 REQUEST_NOT_FOUND`
- 已经播放或撤回：`409 INVALID_STATE_TRANSITION`

## 查看队列

由 B 实现，契约在 Issue #8 中确认。

```http
GET /api/queue
```

响应必须按下一首到最后一首的顺序列出 `PENDING` 歌曲，不改变轮播状态。

## 切到下一首

由 B 实现，契约在 Issue #8 中确认。

```http
POST /api/queue/next
```

空队列返回 `409 QUEUE_EMPTY`。成功切歌必须原子地更新当前歌曲、已播放状态和轮播进度。

## 错误代码

| HTTP 状态 | code | 场景 |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | 字段缺失、空白或超出限制 |
| 404 | `REQUEST_NOT_FOUND` | 请求 ID 不存在 |
| 409 | `INVALID_STATE_TRANSITION` | 撤回已播放或已撤回歌曲 |
| 409 | `QUEUE_EMPTY` | 没有可播放歌曲 |
| 503 | `SERVICE_UNAVAILABLE` | 客户端无法连接服务 |
