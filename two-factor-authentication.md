# 二要素認証（TOTP）

## 起動設定

`.env` に `TWO_FACTOR_ENCRYPTION_KEY` を設定してください。値は安全な乱数32バイトをBase64にしたものです。PowerShellでの生成例:

```powershell
$keyBytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
try {
    $rng.GetBytes($keyBytes)
    [Convert]::ToBase64String($keyBytes)
} finally {
    $rng.Dispose()
}
```

キーは秘密情報として管理し、再起動時も同じ値を使用してください。既存の登録がある状態で変更・紛失すると復号できません。未設定時は通常ログインできますが、新規2FA登録はできません。Docker Composeにも同じ環境変数が渡されます。`user_two_factor` テーブルは起動時に既存DBへ追加されます。

## 使い方

1. ログインしてToDo一覧の「二要素認証の設定」（`/settings/2fa`）へ進みます。
2. 「登録を開始」からGoogle AuthenticatorでQRコードを読み取ります。手動キーでも登録できます。
3. 10分以内に6桁のコードを入力して有効化します。確認前は有効化されません。
4. 次回以降はパスワード認証後に認証コード画面が表示されます。5分以内に入力してください。
5. 設定画面で未使用の認証コードを入力すると無効化できます。登録・ログイン直後は次のコードに切り替わるまで待ってください。

RFC 6238のHMAC-SHA1・30秒周期・6桁を使用し、前後1周期の時刻差を許容します。秘密鍵は160ビット乱数のBase32表現をAES-256-GCMで暗号化して保存します。QRはZXingでサーバー内生成し、外部サービスには送信しません。登録画面はキャッシュを禁止します。

検証成功済みの時間ステップはDBで記録し、再利用を禁止します。ログイン／無効化で5回失敗するとアカウント単位で5分間停止します。登録確認は1セッション・10分間につき5回までです。2FA待機中は認証済みSecurityContextを保存せず、ToDo・APIを含むアプリへのアクセスを遮断します。設定変更とコード送信はCSRFで保護します。

既存の公開ToDo画面・API・MCP、共有リンクの匿名アクセス方針は維持しています。2FAはアカウントでのログインに適用され、アプリ全体を非公開にする機能ではありません。ユーザー管理は既存のSpring Security設定ユーザーを使用し、2FA設定はユーザー名ごとに永続化します。

端末紛失時のセルフサービス復旧・リカバリーコードはありません。管理者が本人確認後、対象ユーザーの `user_two_factor` レコードを削除し、再登録を案内してください。運用時はHTTPSとサーバー時刻同期を使用してください。

参照: [RFC 6238](https://www.rfc-editor.org/rfc/rfc6238)、[Spring Security認証の永続化](https://docs.spring.io/spring-security/reference/servlet/authentication/persistence.html)、[ZXing](https://github.com/zxing/zxing)。
