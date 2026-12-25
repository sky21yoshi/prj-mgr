# Quickstart & Validation Guide: 横断検索

**Feature**: `034-global-search`  
**References**: [spec.md](./spec.md) | [data-model.md](./data-model.md) | [search-api.md](./contracts/search-api.md) | [search-ui.md](./contracts/search-ui.md)

## 1. 前提条件

- Java 21 / Maven が利用可能であること
- 新規 DDL マイグレーションは不要（既存 6 テーブルに対する読み取り専用検索）

## 2. 自動テスト・品質検証コマンド

### Backend

```powershell
cd backend
mvn clean test checkstyle:check spotless:check spotbugs:check
```

### Frontend

```powershell
cd frontend
mvn clean test checkstyle:check spotless:check spotbugs:check
```

## 3. エンドツーエンド手動検証シナリオ

1. **6 種別一括検索と詳細遷移（US1）**:
   - 共通キーワードを含むチケット・Wiki・チケットコメント・コミット・ニュース・ニュースコメントを作成し、共通ヘッダーのクイック検索欄へキーワードを入力して Enter を押下する。
   - 6 種別すべてが結果に表示され、キーワードが `<mark>` で強調表示され、各リンクから正しい詳細画面へ遷移できることを確認する。
2. **複数語 AND・タイトルのみ検索・種別／プロジェクト絞り込み・条件保持（US1, US2）**:
   - 空白区切りの 2 語で AND 検索し、両方を含む項目のみヒットすることを確認する。
   - 「タイトルのみ検索」をチェックして検索し、本文・コメント・コミットのみ一致する項目が除外されることを確認する。
   - 種別チェックボックスとプロジェクトで絞り込み、詳細画面から `/search` へ戻った際に条件が自動復元され、「クリア」で初期化されることを確認する。
3. **非公開プロジェクト秘匿・XSS／ワイルドカード安全性（US3, Edge Cases）**:
   - 非公開プロジェクトに固有キーワードを登録し、未参加ユーザーで検索しても結果・種別別件数ともに 0 件となり、非公開プロジェクト指定は 403 拒否されることを確認する。
   - `%` や `<script>alert(1)</script>` を含むキーワードで検索しても全件誤ヒットやスクリプト実行が起きないことを確認する。
