# Quickstart Validation Guide: 添付ファイル（チケットへの画像・資料添付）機能の追加

**Feature**: `026-issue-attachments`  
**Date**: 2026-12-23

---

## 1. DB マイグレーション（既存稼働環境）

```powershell
# 既存 PostgreSQL コンテナへ冪等マイグレーション SQL を適用
Get-Content DDL\08_create_issue_attachments.sql | docker compose exec -T db psql -U prjmgr -d prjmgr
```

---

## 2. 自動テスト・品質ゲート実行

```powershell
# Backend（単体・MockMvc 統合テスト + Checkstyle + Spotless + JaCoCo）
Set-Location backend
mvn spotless:apply test checkstyle:check spotless:check

# Frontend（Controller テスト + Checkstyle + Spotless + JaCoCo）
Set-Location ..\frontend
mvn spotless:apply test checkstyle:check spotless:check
```

- 期待結果：両モジュールともに `BUILD SUCCESS`、テスト失敗 0 件、Checkstyle 違反 0 件、Spotless 差分 0 件。

---

## 3. 検証シナリオ（契約・データモデル準拠）

詳細は [contracts/attachment-api.md](contracts/attachment-api.md)・[contracts/attachment-ui.md](contracts/attachment-ui.md)・[data-model.md](data-model.md) を参照。

1. **アップロード・一覧・ダウンロード・変更履歴記録（US1）**:
   - チケット詳細画面（`/issues/{id}`）から PDF / テキストファイルを添付し、一覧表示・原本一致ダウンロード・変更履歴への追加記録を確認する。
2. **画像インラインプレビュー（US2）**:
   - PNG / JPEG 画像を添付し、チケット詳細画面上にサムネイルが表示され、クリックで原寸表示・ダウンロードできること、非画像には画像枠が出ないことを確認する。
3. **削除・権限・セキュリティ検証（US3）**:
   - 0 バイト・10MB 超・21 件目・`.html` / `.svg` / `.exe` が `400` で拒否されることを確認する。
   - 非公開プロジェクト非メンバーによる一覧・プレビュー・ダウンロード・アップロード・削除が `403` で拒否されること、閲覧専用メンバーによるアップロード・削除が `403` で拒否されることを確認する。
   - チケット削除時に添付ファイルが連動削除されることを確認する。
