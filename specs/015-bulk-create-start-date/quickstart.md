# Quickstart & Validation Guide: テンプレート一括チケット起票画面への開始日追加

**Feature**: `015-bulk-create-start-date`  
**Date**: 2026-12-15

## 前提条件

- Java 21 / Maven が利用可能であること。
- `specs/015-bulk-create-start-date/contracts/bulk-create-start-date-api.md` および `data-model.md` に沿った変更が適用済みであること。

## 1. 自動テスト・静的解析の実行

```powershell
# Backend（単体・統合テスト + Checkstyle + Spotless）
mvn -f backend/pom.xml clean spotless:apply test checkstyle:check spotless:check

# Frontend（MockMvc コントローラテスト + Checkstyle + Spotless）
mvn -f frontend/pom.xml clean spotless:apply test checkstyle:check spotless:check
```

### 期待結果

- Backend / Frontend ともに全テスト PASS、Checkstyle 0 違反、Spotless clean。
- 以下の新規検証ケースがすべて成功すること：
  1. **Backend**: `startDate` 指定ありで一括起票し、作成された全チケット（親子セット同時起票の親・子含む）に `startDate` が設定されること。
  2. **Backend**: `startDate` 省略（`null`）で一括起票し、既存どおり開始日未設定で作成されること。
  3. **Backend**: `startDate` に不正な日付文字列を送信した場合に `400 Bad Request` となりチケットが 0 件作成（ロールバック）されること。
  4. **Frontend**: `GET /issues/bulk-new` に `name="startDate"`・`type="date"`・初期値空欄の入力欄が表示されること。
  5. **Frontend**: `POST /issues/bulk-new` で有効な `startDate` 指定時は `LocalDate` として Backend API へ渡され、空欄時は `null`、不正日付時は API を呼ばず `errorMessage` でリダイレクトされること。

## 2. 手動確認シナリオ（任意・Docker 起動時）

1. `/issues/bulk-new` を開き、「担当者（共通・任意）」の横に「開始日（共通・任意）」が空欄で表示されることを確認する。
2. 開始日に任意の日付（例：`2026-12-20`）を入力し、別テンプレートへ切り替えても開始日の入力値が保持されることを確認する。
3. 「一括登録を実行」をクリックし、作成された全チケットの詳細画面で開始日が `2026-12-20` になっていることを確認する。
4. 開始日を空欄のまま一括登録を実行し、従来どおり開始日未設定で起票できることを確認する。
