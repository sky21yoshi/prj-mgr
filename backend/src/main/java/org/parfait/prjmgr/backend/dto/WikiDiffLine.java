package org.parfait.prjmgr.backend.dto;

/** Wiki 版間差分の 1 行を表す DTO。 */
public record WikiDiffLine(
    String type, Integer oldLineNumber, Integer newLineNumber, String text) {}
