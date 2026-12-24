package org.parfait.prjmgr.backend.dto;

import java.util.List;

/**
 * ニュース作成権限確認レスポンス DTO。
 *
 * @param canCreateGlobal システム全体のお知らせを作成可能か
 * @param canCreateInProject 指定プロジェクト（またはいずれかのプロジェクト）でニュース作成可能か
 * @param creatableProjectIds ニュース作成可能なプロジェクト ID 一覧
 */
public record NewsPermissionResponse(
    boolean canCreateGlobal, boolean canCreateInProject, List<Long> creatableProjectIds) {}
