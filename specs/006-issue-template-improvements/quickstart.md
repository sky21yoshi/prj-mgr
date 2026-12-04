# Quickstart Validation Guide: チケットテンプレートの改善

## 前提条件

- `backend/` および `frontend/` のビルド・テストが実行可能な環境（Java 21 + Maven）
- 参照仕様: [spec.md](file:///c:/repos/prj-mgr/specs/006-issue-template-improvements/spec.md)、[data-model.md](file:///c:/repos/prj-mgr/specs/006-issue-template-improvements/data-model.md)、[issue-template-api.md](file:///c:/repos/prj-mgr/specs/006-issue-template-improvements/contracts/issue-template-api.md)

## 1. 自動テスト・静的解析コマンド

```powershell
# バックエンド単体・結合テスト + Checkstyle + Spotless
mvn -f backend/pom.xml test checkstyle:check spotless:check

# フロントエンドテスト + Checkstyle + Spotless
mvn -f frontend/pom.xml test checkstyle:check spotless:check
```

## 2. E2E 手動検証シナリオ

1. **テンプレート複数行説明・上下並び替え・複製（US4）**
   - `/issue-templates/new` で明細2行を追加し、1行目の説明に改行を含むテキストを入力する。
   - 2行目の「↑」ボタンで1行目と順序を入れ替えて保存し、再編集画面で順序と改行が保持されていることを確認する。
   - `/issue-templates` 一覧で対象行の「複製して新規作成」をクリックし、`(コピー)` 付きの名称・同じ明細で新規登録画面が開くことを確認して保存する。

2. **一括起票プレビュー・スキップ・個別上書き・変数展開・親子セット起票（US1, US2）**
   - 題名や説明に `{{機能名}}`・`{{対象日}}` を含む3明細テンプレートを作成する。
   - `/issues/bulk-new` でそのテンプレートを選択し、変数入力欄（`機能名`, `対象日`）と3行の明細プレビューが表示されることを確認する。
   - `機能名` に値を入力、`対象日` は未入力のままにし、2行目のチェックを外し、3行目の題名・担当者・予定工数を上書きし、「1件目を親チケット、2件目以降を子チケットとして作成する」を ON にして実行する。
   - 作成された2件のチケットで、`{{機能名}}` が置換・`{{対象日}}` が空文字置換されており、2件目の親チケットに1件目が設定されていることを確認する。

3. **通常の新規チケット画面からのテンプレート適用（US3）**
   - `/issues/new` を開き、上部の「テンプレートから入力」からテンプレートを選択する。
   - トラッカー・ステータス・優先度・題名・説明・予定工数に先頭明細の内容が自動入力され、変数入力欄への入力が題名・説明に反映された状態でチケット登録できることを確認する。
