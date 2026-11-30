# Webhook連携

## ローカルで成功ログを確認する

プロジェクト直下で `java tools/WebhookReceiver.java` を実行し、そのまま起動しておきます。
管理画面でURL `http://127.0.0.1:9090/webhook-check`、イベント「すべて」、
シークレット `test-secret-123` を登録し、「テスト送信」後に「ログを再読み込み」を押します。
HTTP 200・成功になれば確認完了です。受信サーバーは実際の本文の署名を検証し、不一致時は401を返します。
停止は受信サーバーを起動したターミナルでCtrl+Cです。
この手順はアプリをホスト上で実行する場合用です。Docker内からの127.0.0.1はコンテナ自身を指します。

タスク一覧の「Webhook管理」または `/admin/webhooks` を開き、管理者でログインします。
HTTP(S) URL、イベント種別、受信側と共有するシークレットを登録できます。
追加・削除・テスト送信には既存の管理者認証とCSRF保護が適用されます。

- `task.created`: 作成（CSV一括登録・複製・サブタスク作成を含む）
- `task.updated`: 更新（状態一括更新・復元・ピン留め・親タスク状態の自動更新を含む）
- `task.deleted`: 削除（一括削除・サブタスク削除を含む）
- `*`: 上記すべて
- `webhook.test`: 指定したWebhookのみへのテスト送信。taskはnull。

読み取り操作は通知しません。DBトランザクションのコミット後、ApplicationEventPublisherから
@EventListener + @Asyncへ渡し、専用スレッドプールでRestTemplateによるJSON POSTを実行します。
本文は `id`（UUID）、`event`、`occurredAt`（UTC）、`task` の構成です。
taskにはid/title/category/priority/completed/dueDate/parentIdを含みます。

`X-Webhook-Signature` は `sha256=` + シークレットを鍵として生のリクエスト本文の
UTF-8バイト列に対して計算したHMAC-SHA256の小文字16進数です。
受信側でも同じ計算を行い、定数時間比較で検証してください。
`X-Webhook-Id` と `X-Webhook-Event` も送信します。

2xxを成功とし、HTTPステータス・接続失敗をwebhook_logsへ記録します。
画面には最新100件を表示し、Webhookを削除してもログは保持します。
接続タイムアウトは3秒、読み取りは5秒です。シークレット・レスポンス本文はログに記録しません。
webhooksテーブルのシークレットはDBに保存されるため、DBへのアクセスを制限してください。

新規環境用SQLはinitdb/10_create_webhooks.sql、既存環境用は
migrations/20261130_add_webhooks.sqlです。起動時も冪等なDDLでテーブルを作成します。

配送はメモリ内の非同期キューを用いた1回送信です。自動再試行・永続キューはありません。
プロセス停止やキュー満杯時には通知が失われる可能性があります。
送信先は管理者が信頼できるURLを登録してください。プライベートネットワークのURLも許可します。
