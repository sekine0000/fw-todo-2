# 操作履歴とUndo

タスク一覧の「操作履歴・Undo」から `/operation-history` を開きます。履歴は新しい順、100件単位で表示します。変更前後のJSONを確認し、操作後5分以内にUndoできます。

- `POST /api/undo/{historyId}`: 成功時204、履歴なし404、期限切れ・実行済み・後続の変更あり409。画面のCSRFトークンをヘッダーで送信します。
- `operation_history`: 操作種別、変更前後のJSON配列、操作時刻、Undo済みフラグを保存します。日時は既存アプリと同じローカル日時を使用します。
- 通常の更新・削除、一括更新・削除、サブタスク操作、ピン留め、復元、カンバン状態変更を記録します。作成、並べ替え、アーカイブ操作そのものは履歴の対象外です。
- 親の完了状態など連動する変更も一つの履歴に保存します。サブタスク削除はUndoできるよう論理削除に統一しました。
- 履歴取得・保存は既存のサービスのトランザクション内で実行し、Undoもトランザクションで一括復元します。行ロックと変更後データの照合により二重Undoと後続編集の上書きを防ぎます。
- 起動時にテーブルを作成します。手動適用する場合は `migrations/20261130_add_operation_history.sql` を使用します。新規DB用のDDLも `initdb/11_create_operation_history.sql` に追加しています。

検証: `./mvnw.cmd -Dtest=OperationHistoryTests,TransactionTests,BulkDeleteTests,BulkStatusTests,KanbanTests test`。テスト用H2ではJDBCのJSON文字列バインドがMySQLと異なるため、DDL作成確認後のスナップショット保存先にVARCHARを使用しています。
