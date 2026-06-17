package com.likelion.likelionS3.image;

import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.model.ObjectMetadata;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.UUID;

@Service
@RequiredArgsConstructor    // final 필드 생성자 자동 생성 (Lombok)
public class S3Uploader {

    private final AmazonS3 amazonS3;  // S3Config에서 만든 빈 자동 주입

    @Value("${cloud.aws.s3.bucket}")
    private String bucket;            // application.yml에서 버킷명 주입

    public String upload(MultipartFile file) throws IOException {

        // ① 중복 방지 파일명 생성, 파일명이 같으면 덮어써지기 때문에 이를 방지
        String fileName = UUID.randomUUID() + "_" + file.getOriginalFilename();

        // ② S3에 전달할 파일 정보 세팅
        ObjectMetadata metadata = new ObjectMetadata();
        metadata.setContentLength(file.getSize());
        metadata.setContentType(file.getContentType());

        // ③ 실제 업로드
        amazonS3.putObject(bucket, fileName, file.getInputStream(), metadata);

        // ④ 업로드된 파일 URL 반환
        return amazonS3.getUrl(bucket, fileName).toString();
    }
    // 이미지 수정 시, 이전 이미지가 S3버킷에서 함께삭제되도록 구현
    // 매개변수: MultipartFile이 아님: 이건 사용자가 새로 보낸 파일이고, 기존 DB에 저장된 이미지로 삭제해야하는데, MultipartFile형태가 아니라, Url형태로 저장되있기 때문에 url로 받아야한다.
    public void delete(String imageUrl) { //DB에 저장된 Url을 매개변수로 받는다.
        if (imageUrl == null || imageUrl.isBlank()) { //이미지가 없는 게시물일수도 있다
            return;
        }
        String key = imageUrl.substring(imageUrl.lastIndexOf("/") +1); // S3에서 삭제할때는 전체 Url이 필요한게 아니라, object 키가 필요하고, 통상 /위치 뒤에 있고 그부분부터 찾는다.
        // +1해서 마지막 / 바로 다음 글자부터 가져온다.
        amazonS3.deleteObject(bucket,key); // 실제 버킷에서 해당 key를 가진 파일을 삭제한다.
    }
}