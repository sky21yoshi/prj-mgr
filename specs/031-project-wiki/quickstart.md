# Quickstart & Validation Guide: Wiki（ドキュメント・議事録管理）の実装

**Date**: 2026-12-24
**Feature**: [spec.md](spec.md) | [data-model.md](data-model.md) | [contracts/wiki-api.md](contracts/wiki-api.md)

## 1. 既存 PostgreSQL 環境へのマイグレーション

既存の Docker PostgreSQL 環境では、以下の冪等マイグレーション SQL を適用します。

```powershell
Get-Content DDL/10_create_wiki_tables.sql -Raw | docker compose exec -T db psql -U prjmgr -d prjmgr
```

## 2. 自動テスト・Lint 品質ゲート

Backend・Frontend 両モジュールで以下を実行し、全テスト合格・Checkstyle 違反 0 件・Spotless 準拠を確認します。

```powershell
cd backend; mvn spotless:apply test checkstyle:check spotless:check
cd frontend; mvn spotless:apply test checkstyle:check spotless:check
```

## 3. 主要検証シナリオ（End-to-End）

1. **作成・プレビュー・階層・検索・Wiki リンク（US1）**:
   - プロジェクト詳細画面の「Wiki」ボタンから `/projects/{id}/wiki` を開き、親ページ「議事録」および子ページ「2026-12-24 定例」をマークダウン（プレビュー切替確認）で作成する。
   - 一覧画面に階層インデントが表示され、キーワード検索で絞り込めること、本文内の `[[議事録]]` が既存ページへ、`[[未作成ページ]]` が新規作成フォーム（タイトル事前入力）へ遷移することを確認する。
2. **版履歴・差分比較・復元・子ページ保護削除（US2）**:
   - ページを複数回編集（変更コメント付き）し、履歴一覧・過去版閲覧・2 版間差分表示（追加／削除行）・過去版復元（新版生成）を確認する。
   - 変更なしで保存した際に新版が増えず「変更はありませんでした。」が表示されることを確認する。
   - 親ページを削除した際、子ページが削除されずルート階層へ安全に移行することを確認する。
3. **権限境界・同時編集競合・活動連携・エクスポート（US3）**:
   - 非公開プロジェクト外ユーザーは閲覧・操作すべて `403`、閲覧のみメンバーは作成・編集・削除不可かつボタン非表示、開発者（`ISSUE_EDIT`）は作成・編集・復元可かつ削除不可、管理者（`ISSUE_DELETE` / `PROJECT_MANAGE` / システム管理者）は削除可であることを確認する。
   - 2 タブで同時編集し、古い `expectedVersion` での保存が競合エラーとして拒否されることを確認する。
   - 活動タイムライン（`/activities`）に「Wiki更新」が表示されて対象ページへ遷移できること、`.md` エクスポートが正常ダウンロードできることを確認する。
