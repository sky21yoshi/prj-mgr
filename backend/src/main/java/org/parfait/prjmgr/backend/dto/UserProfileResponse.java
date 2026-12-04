package org.parfait.prjmgr.backend.dto;

import java.util.List;

/**
 * ユーザー自身のプロフィール情報および参加プロジェクトのロール情報を返すレスポンス DTO。
 *
 * @param user ユーザー基本情報
 * @param projectRoles 参加プロジェクトごとの保持ロール・追加可能ロール一覧
 */
public record UserProfileResponse(UserResponse user, List<ProjectRoleSummary> projectRoles) {

  /**
   * 参加プロジェクト単位のロール情報サマリ。
   *
   * @param projectId プロジェクトID
   * @param projectName プロジェクト名
   * @param projectIdentifier プロジェクト識別子
   * @param currentRoles 現在保持しているロール一覧
   * @param addableRoles 追加可能な下位または同等のロール一覧
   */
  public record ProjectRoleSummary(
      Long projectId,
      String projectName,
      String projectIdentifier,
      List<RoleSummary> currentRoles,
      List<RoleSummary> addableRoles) {}

  /**
   * ロールの簡易情報 DTO。
   *
   * @param id ロールID
   * @param name ロール名
   * @param displayOrder 表示順（小さいほど上位権限）
   */
  public record RoleSummary(Long id, String name, int displayOrder) {}
}
