package org.parfait.prjmgr.backend.dto;

/** 認証成功レスポンス DTO。 */
public record AuthResponse(String accessToken, String tokenType, UserResponse user) {}
