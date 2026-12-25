# Quickstart Validation Guide: チケット一覧フィルタへの「未クローズ」オプション追加とデフォルト設定

**Feature**: `008-issue-open-status-filter`  
**Date**: 2026-12-07

## 1. 前提条件

- Java 21、Maven、および Docker Desktop（実機確認時）が利用可能であること
- 設計詳細の参照先:
  - 仕様書: [spec.md](spec.md)
  - データ・パラメータ仕様: [data-model.md](data-model.md)
  - API・画面契約: [contracts/issue-open-status-filter-api.md](contracts/issue-open-status-filter-api.md)

## 2. 自動テスト・品質ゲート検証コマンド

実装完了後、`backend` および `frontend` の両モジュールで以下を実行し、全テスト・Checkstyle・Spotless がパスすることを確認する。

```powershell
mvn -f backend/pom.xml spotless:apply test checkstyle:check spotless:check
mvn -f frontend/pom.xml spotless:apply test checkstyle:check spotless:check
```

期待結果:

- **Backend**: `GET /api/issues?openOnly=true` が未クローズチケットのみ返すこと、`openOnly` 未指定時はクローズ済み含む全件を返すこと（後方互換）、他条件（プロジェクト・担当グループ・キーワード等）と併用できることがテストでパス
- **Frontend**: `GET /issues` のデフォルト「未クローズ」選択、`statusId=all` での全件取得、`statusId=<id>` での個別ステータス取得、ページングリンクへの `statusId` 引き継ぎ、不正 `statusId` 時の安全な 0 件表示が MockMvc テストでパス
- Checkstyle 違反 0 件、Spotless フォーマット違反 0 件

## 3. エンドツーエンド手動検証シナリオ

```powershell
docker compose up -d --build
```

ブラウザで `http://localhost:8081` にログインし、以下を確認する:

1. **デフォルト表示（US1）**: ヘッダーから「チケット」を開き、ステータスが「未クローズ」になっており、「完了」「却下」などのクローズ済みチケットが表示されないことを確認する。
2. **切替・ページング（US2）**: ステータスを「すべて」に切り替えてクローズ済みチケットが表示されること、また個別ステータス（「完了」など）で絞り込めること、ページ切替後もステータス選択が維持されることを確認する。
3. **他条件併用・リセット（US3）**: 「未クローズ」＋プロジェクト／担当グループ／キーワードで絞り込めること、「リセット」を押すと他条件が消えてステータスが「未クローズ」へ戻ることを確認する。
4. **ダッシュボード後方互換**: トップページ（`/`）の「最近のチケット」が従来どおり表示されることを確認する。
