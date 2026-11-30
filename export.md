# Excel・PDFエクスポート

一覧画面の「ダウンロード」からExcel・PDF・既存のCSVを選択できます。
検索キーワード、ジャンル、並び順、完了表示、お気に入り、ごみ箱の条件を引き継ぎ、ページをまたぐ全検索結果を出力します。

- `GET /export/excel`: Apache POIの.xlsx（ヘッダー配色・固定行・フィルター付き）
- `GET /export/pdf`: iText 8のPDF（横向きA4、ページごとに表ヘッダーを再表示）

パラメーターは `keyword`、`category`、`order`（asc/desc/manual）、`showCompleted`、`favoriteOnly`、`trash=1`。
直接アクセスでの `showCompleted` はtrueが既定値です。一覧画面からは画面の値を渡します。
ResponseEntity<byte[]>で返却し、ファイル名は日本時間の `todos_yyyy-MM-dd.xlsx` / `.pdf` です。

PDFにはNoto Sans CJK JP Regularを同梱し、サブセットを埋め込みます。
フォントの配布元: https://github.com/notofonts/noto-cjk
フォントライセンス: `src/main/resources/fonts/OFL.txt`（SIL Open Font License 1.1）。
iTextはAGPLまたは商用ライセンスで提供されています。配布・運用時には採用するライセンスに従ってください。

検証: `./mvnw -Dtest=TodoExportTests test`
