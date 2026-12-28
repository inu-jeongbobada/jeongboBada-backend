package com.inu.jeongbobada.domain.material.dto.response;

import com.inu.jeongbobada.domain.material.entity.Material;
import com.inu.jeongbobada.domain.material.enums.MaterialType;
import com.inu.jeongbobada.global.file.FileType;

import java.time.LocalDateTime;
import java.util.List;

// 관리자 학습자료 목록 한 줄 (#222). 본문과 파일은 기존 상세·내려받기 API로 본다
public record AdminMaterialResponse(
    Long materialId,
    Long courseId,
    String courseName,
    String title,
    String nickname,
    List<MaterialType> materialTypes,
    String fileName,
    String fileType,
    long fileSize,
    LocalDateTime createdAt
) {
    public static AdminMaterialResponse from(Material material) {
        return new AdminMaterialResponse(
            material.getMaterialId(),
            material.getCourse().getCourseId(),
            material.getCourse().getCourseName(),
            material.getTitle(),
            material.getUser().getNickname(),
            material.getMaterialTypes().stream().sorted().toList(),
            material.getOriginalFileName(),
            FileType.extensionOfKey(material.getFileKey()),
            material.getFileSize(),
            material.getCreatedAt()
        );
    }
}
