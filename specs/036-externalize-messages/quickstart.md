# Quickstart Validation Guide: プログラム内メッセージの外部ファイル化・多言語対応

**Feature**: `036-externalize-messages`  
**Date**: 2026-12-28

## 前提条件

- Java 21 / Maven が利用可能であること。
- 仕様・契約は [data-model.md](./data-model.md) および [contracts/i18n-contract.md](./contracts/i18n-contract.md) を参照。

## 1. 自動テスト・品質ゲート検証

### Backend 検証

```powershell
Set-Location backend
mvn spotless:check checkstyle:check test spotbugs:check
```

**期待結果**:

- `MessageCatalogConsistencyTest`（日英キー完全一致・非空・プレースホルダー整合・未定義キーフォールバック）がパスすること。
- `Accept-Language: ja` / `Accept-Language: en` に応じた API エラー・Bean Validation・活動種別・履歴差分ラベルの切替統合テストがパスすること。
- 既存全テスト・Spotless・Checkstyle が失敗・違反 0 件でパスすること。

### Frontend 検証

```powershell
Set-Location frontend
mvn spotless:check checkstyle:check test spotbugs:check
```

**期待結果**:

- `MessageCatalogConsistencyTest`（日英キー完全一致・非空・プレースホルダー整合・未定義キーフォールバック）がパスすること。
- 未ログイン時 `?lang=en` / `?lang=ja` 切替、ログインユーザーの `language=en` / `language=ja` による画面ラベル・フラッシュメッセージ・CSV ヘッダー切替、および `BackendApiClient` の `Accept-Language` ヘッダー伝播テストがパスすること。
- 既存全テスト・Spotless・Checkstyle が失敗・違反 0 件でパスすること。

## 2. 手動エンドツーエンド確認シナリオ

1. **未ログイン時の言語切替**:
   - `/login` を開き、初期表示が日本語であることを確認する。
   - 言語切替リンク（`English`）をクリックし、ログイン画面のタイトル・ラベル・ボタン・エラーメッセージが英語へ切り替わることを確認する。
2. **ログイン後のユーザー言語設定切替**:
   - ログイン後、プロフィール画面（`/profile`）で言語設定を `en` に変更して保存する。
   - ヘッダーナビゲーション、ダッシュボード、プロジェクト、チケット、ロードマップ、工数管理（作業分類が `Development` / `Design` 等で表示）、工数レポート、Wiki、お知らせ、横断検索が英語で表示されることを確認する。
   - 入力エラーや権限エラーを発生させ、Backend からのエラーメッセージも英語で表示されることを確認する。
   - チケット CSV エクスポート／工数レポート CSV エクスポートを実行し、英語列ヘッダーで出力されることを確認する。
3. **日本語への復元とデータ不変性**:
   - 言語設定を `ja` へ戻し、全画面・エラー・CSV が日本語へ戻ること、および英語モードで登録した工数の作業分類が日本語モードでも同一分類として正しく集計されることを確認する。
