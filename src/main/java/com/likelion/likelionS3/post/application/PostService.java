package com.likelion.likelionS3.post.application;

import com.likelion.likelionS3.common.exception.BusinessException;
import com.likelion.likelionS3.common.response.code.ErrorCode;
import com.likelion.likelionS3.image.S3Uploader;
import com.likelion.likelionS3.member.domain.Member;
import com.likelion.likelionS3.member.domain.repository.MemberRepository;
import com.likelion.likelionS3.post.api.dto.request.PostSaveRequestDto;
import com.likelion.likelionS3.post.api.dto.request.PostUpdateRequestDto;
import com.likelion.likelionS3.post.api.dto.response.PostInfoResponseDto;
import com.likelion.likelionS3.post.domain.Post;
import com.likelion.likelionS3.post.domain.repository.PostRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostService {

    private final MemberRepository memberRepository;
    private final PostRepository postRepository;
    private final S3Uploader s3Uploader;

    // 게시물 저장
    @Transactional
    public void postSave(PostSaveRequestDto postSaveRequestDto, MultipartFile image) {
        Member member = memberRepository.findById(postSaveRequestDto.memberId()).orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND_EXCEPTION, ErrorCode.MEMBER_NOT_FOUND_EXCEPTION.getMessage() + postSaveRequestDto.memberId()));

        //추가
        String imageUrl = null;
        if (image != null && !image.isEmpty()) {
            try{
                imageUrl = s3Uploader.upload(image);
            } catch (IOException e) {
                throw new BusinessException(ErrorCode.FILE_UPLOAD_FAIL_EXCEPTION, ErrorCode.FILE_UPLOAD_FAIL_EXCEPTION.getMessage());
            }
        }
        
        Post post = Post.builder()
                .title(postSaveRequestDto.title())
                .contents(postSaveRequestDto.contents())
                .imageUrl(imageUrl) //이미지 없으면 null, 있으면 S3 URL
                .member(member)
                .build();

        postRepository.save(post);
    }

    // 특정 작성자가 작성한 게시글 목록을 조회
    public Page<PostInfoResponseDto> postFindMember(Long memberId, Pageable pageable) {
        Member member = memberRepository.findById(memberId).orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND_EXCEPTION, ErrorCode.MEMBER_NOT_FOUND_EXCEPTION.getMessage() + memberId));

        Page<Post> posts = postRepository.findByMember(member, pageable);
        return posts.map(PostInfoResponseDto::from);
    }

    // 게시물 수정
    @Transactional
    public void postUpdate(Long postId, PostUpdateRequestDto postUpdateRequestDto, MultipartFile image) {
        Post post = postRepository.findById(postId).orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND_EXCEPTION, ErrorCode.POST_NOT_FOUND_EXCEPTION.getMessage() + postId));
        post.update(postUpdateRequestDto);

        if (image != null && !image.isEmpty()) { //요청할때 이미지가 들어왔는지 확인 (이미지 저장하는 실습과 같음)
            try {
                String oldImageUrl = post.getImageUrl(); // 기존 이미지 삭제하기 위해 이미지 url를 저장해둠
                String newImageUrl = s3Uploader.upload(image); // 새 이미지를 S3에 업로드 하고, url를 newImageUrl에 저장해둠
                post.updateImageUrl(newImageUrl); //새 이미지 Url로 변경함
                s3Uploader.delete(oldImageUrl); // 기존 이미지 url 삭제함
            } catch (IOException e) {
                throw new BusinessException(ErrorCode.FILE_UPLOAD_FAIL_EXCEPTION, ErrorCode.FILE_UPLOAD_FAIL_EXCEPTION.getMessage());
            }
        }
    }

    // 게시물 삭제
    @Transactional
    public void postDelete(Long postId) {
        Post post = postRepository.findById(postId).orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND_EXCEPTION, ErrorCode.POST_NOT_FOUND_EXCEPTION.getMessage() + postId));
        postRepository.delete(post);
    }

    //이미지만 삭제
    @Transactional
    public void imageDelete(Long postId) { //포스트 아이디를 받아온다
        Post post = postRepository.findById(postId).orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND_EXCEPTION, ErrorCode.POST_NOT_FOUND_EXCEPTION.getMessage() + postId));
        String imageUrl = post.getImageUrl(); //뭐...url 받아와서 저장하고
        s3Uploader.delete(imageUrl); // S3Uploader 클래스에서 만든 delete 활용해서 지우고..
        post.updateImageUrl(null); // null로 바꿔줌..
    }
}
