# お気に入り

- タスク一覧のスターで追加・解除します。「お気に入りのみ表示」で絞り込みます。ログインは不要で、全員が共通のお気に入りを使います。
- `POST /api/todos/{id}/favorite` はCSRFトークンが必要です。応答例: `{"todoId":1,"favorite":true}`。
- `favorite` テーブルは `todo_id` のみを保持し、主キーで重複を防止します。トランザクション内でタスク行をロックしてトグルを直列化します。
- 新規DBは `initdb/08_create_favorite.sql`、既存DBは起動時の `FavoriteSchemaInitializer` でテーブルを作成します。手動適用用SQLは `migrations/08_create_favorite.sql` にあります。
- 削除済み・アーカイブ済みタスクとサブタスクは追加対象外です。絞り込みは検索条件と組み合わせてDBで適用し、その後10件ずつページングします。
