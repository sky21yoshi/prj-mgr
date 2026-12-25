# Quickstart Validation Guide: チケット一括編集・CSVエクスポート／インポート機能

**Feature**: `009-issue-bulk-edit-csv` | **Date**: 2026-12-08

## 1. 前提条件

- Java 21 / Maven が利用可能であること。
- 自動テストは各モジュールの JUnit / MockMvc / H2 で完結実行できること。
- 実機ブラウザ検証を行う場合は、Docker Compose（`frontend`, `backend`, `db`）またはローカル Spring Boot 起動環境が稼働していること。

## 2. 自動テストおよび品質ゲート検証コマンド

### Backend

```powershell
mvn -f backend/pom.xml spotless:apply test checkstyle:check spotless:check
```

**期待結果**:

- 既存テストに加え、一括編集・CSV エクスポート・CSV インポートの統合テスト（All-or-Nothing ロールバック、`CREATE_ONLY` / `UPSERT`、空セルクリア vs 列なし維持、プロジェクト不一致拒否、権限検証、履歴差分記録）がすべて PASS。
- Checkstyle 違反 0 件、Spotless 差分 0 件。

### Frontend

```powershell
mvn -f frontend/pom.xml spotless:apply test checkstyle:check spotless:check
```

**期待結果**:

- 既存テストに加え、`IssueCsvCodec` 単体テスト（UTF-8 BOM、RFC 4180 カンマ・改行・クォート、日英ヘッダー両対応、数式インジェクション `'` 付与／復元）および `IssueController` MockMvc テスト（一括編集・エクスポート・インポート・テンプレートダウンロード・未選択ガード・サイズ/行数上限）がすべて PASS。
- Checkstyle 違反 0 件、Spotless 差分 0 件。

## 3. エンドツーエンド手動確認シナリオ

1. **チェックボックス選択と一括編集（User Story 1）**:
   - `/issues` を開き、未選択状態で「一括編集」「CSVエクスポート」ボタンが無効であることを確認する。
   - 複数チケットを選択し「一括編集」へ遷移する。
   - ステータスを変更、担当者を「クリア（未設定にする）」、更新コメントを入力して実行し、対象全チケットの該当項目のみ更新・未指定項目維持・変更履歴記録を確認する。
   - 複数プロジェクトにまたがるチケットを選択した際、対象バージョンが変更不可となることを確認する。

2. **選択チケットの CSV エクスポート（User Story 2）**:
   - `/issues` でカンマ・改行・ダブルクォート・先頭 `=` を含むチケットを選択し「CSVエクスポート」を実行する。
   - ダウンロードされた CSV が UTF-8（BOM 付き）・日本語ヘッダー（[data-model.md](data-model.md) 参照）で出力され、先頭 `=` が `'=` に無害化されていること、および表計算ソフトで文字化け・列ずれなく開けることを確認する。

3. **CSV 一括インポート（User Story 3）**:
   - `/issues/import` からテンプレート CSV をダウンロードし、そのまま複数行を追記して「新規作成のみ」モードでアップロードし、全件新規作成されることを確認する。
   - エクスポートした CSV を編集（既存 ID 行の一部更新＋任意項目空欄化＋ID 空欄の新規行追加）し、「新規作成および既存チケット更新」モードでアップロードして、更新・新規作成・変更履歴記録・数式 `'` の復元を確認する。
   - 必須欠落・存在しないプロジェクト／チケット ID・所属プロジェクト不一致・日付逆転を含む CSV をアップロードし、全行ロールバックされて行番号付きのエラー一覧が表示されることを確認する。

契約の詳細は [contracts/issue-bulk-edit-csv-api.md](contracts/issue-bulk-edit-csv-api.md) を参照。
