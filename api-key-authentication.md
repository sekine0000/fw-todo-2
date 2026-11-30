# APIキー認証

`/api/**` は `X-API-Key` ヘッダー、またはログインセッションで認証します。
キー未指定（セッションなし）・不正・失効済みの場合は JSON と HTTP 401 を返します。
公開画面は専用の `/ui-api/**` を使います。`/api/**` の認証要件は維持し、公開ルート・MCP は対象外です。
`/ui-api/**` は画面で使う操作だけを提供し、POST・PUT・PATCH・DELETE には CSRF トークンが必要です。
外部連携には従来どおり `/api/**` と API キーを使ってください。
公開タスク画面の進捗取得・リアルタイム接続は、それぞれ `/todos/progress`・`/todos/events` を使います。
既存の `/api/todos/progress`・`/api/todos/events` は引き続き認証が必要です。
公開カレンダーは読み取り専用の `/calendar/todos`・`/calendar/holidays`・`/calendar/weather` を使います。
対応する `/api/todos`・`/api/holidays`・`/api/weather` の認証要件は変わりません。

## 発行と管理

管理者として `/login` でログインし、セッション Cookie と CSRF トークンを使って操作します。

|操作|エンドポイント|内容|
|---|---|---|
|発行|`POST /admin/api-keys`|JSON `{"name":"automation"}` を送信。201 と `{"key":"todo_..."}` を返します。|
|一覧|`GET /admin/api-keys`|ID、名前、所有者、発行日時のみ。|
|失効|`DELETE /admin/api-keys/{id}`|204。存在しない ID は404。|

発行・失効には CSRF トークン（`X-CSRF-TOKEN`）が必要です。
フルキーは発行レスポンスで一度だけ返し、`Cache-Control: no-store` を指定します。
再表示できないため発行時に保存してください。紛失時は失効して再発行します。
SecureRandom の32バイト（256ビット）を Base64 URL 形式にし、DB の `api_keys` テーブルには
SHA-256 の64桁ハッシュのみ保存します。起動時の SQL 初期化でテーブルが追加されます。

```sh
curl -H "X-API-Key: todo_YOUR_KEY" http://localhost:8080/api/todos
```

APIキーは発行者のユーザー名で認証し、権限は `ROLE_API` です。管理者権限は付与しません。
キーで認証されたリクエストは CSRF トークン不要です。セッション認証の既存 CSRF 検証は継続します。
通常の画面フォームを含む更新リクエストには CSRF トークンが必要です。MCP の `/mcp`・`/mcp/**` はプロトコル用の例外です。
キーが指定されている場合はセッションがあってもキーの検証を優先します。

## レート制限

キーごとの最初のリクエストから1時間の固定窓で1000件まで許可します。
超過時は HTTP 429 と `Retry-After`（秒）を返します。同時アクセスは ConcurrentHashMap.compute で数えます。
期限切れカウンターはリクエスト時に削除します。失効は次のリクエストから反映されます。
カウンターはインメモリのため再起動でリセットされ、複数インスタンス間では共有されません。
セッション認証のリクエストはキー単位のレート制限対象外です。
