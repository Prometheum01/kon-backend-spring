package com.yokaiworks.kon_backend.forum.service.concretes;

import com.yokaiworks.kon_backend.forum.model.dto.CategoryDto;
import com.yokaiworks.kon_backend.forum.model.dto.PostDto;
import com.yokaiworks.kon_backend.forum.model.dto.ThreadDtos.*;
import com.yokaiworks.kon_backend.forum.repository.abstracts.ForumRepository;
import com.yokaiworks.kon_backend.forum.repository.abstracts.ForumRepository.*;
import com.yokaiworks.kon_backend.forum.service.abstracts.ForumService;
import com.yokaiworks.kon_backend.media.model.dto.PageResultDto;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ForumServiceImpl implements ForumService {

    private final ForumRepository forumRepository;

    // -------------------------------------------------------------------------
    // Kategoriler
    // -------------------------------------------------------------------------

    @Override
    public List<CategoryDto> getCategories() {
        List<ForumRepository.FlairData> flairs = forumRepository.findAllFlairs();
        List<com.yokaiworks.kon_backend.forum.model.entity.ForumCategory> all =
                forumRepository.findAllCategories();

        // Ana kategoriler
        List<com.yokaiworks.kon_backend.forum.model.entity.ForumCategory> parents =
                all.stream().filter(c -> c.parentId() == null).toList();

        // Alt kategorileri parent'a göre grupla
        Map<Integer, List<com.yokaiworks.kon_backend.forum.model.entity.ForumCategory>> childrenMap =
                all.stream()
                        .filter(c -> c.parentId() != null)
                        .collect(Collectors.groupingBy(
                                com.yokaiworks.kon_backend.forum.model.entity.ForumCategory::parentId
                        ));

        return parents.stream()
                .map(parent -> {
                    List<CategoryDto> children = childrenMap
                            .getOrDefault(parent.id(), List.of())
                            .stream()
                            .map(child -> new CategoryDto(
                                    child.id(), child.name(), child.slug(),
                                    child.description(), child.displayOrder(),
                                    child.requiresFlair(), child.modOnlyPost(),
                                    forumRepository.countThreadsByCategory(child.id()),
                                    List.of()
                            ))
                            .toList();

                    return new CategoryDto(
                            parent.id(), parent.name(), parent.slug(),
                            parent.description(), parent.displayOrder(),
                            parent.requiresFlair(), parent.modOnlyPost(),
                            forumRepository.countThreadsByCategory(parent.id()),
                            children
                    );
                })
                .toList();
    }

    // -------------------------------------------------------------------------
    // Thread'ler
    // -------------------------------------------------------------------------

    @Override
    public PageResultDto<ThreadCardDto> getThreadsByCategory(String categorySlug, String sort,
                                                             int page, int perPage,
                                                             Long viewerUserId) {
        page    = Math.max(page, 1);
        perPage = Math.min(Math.max(perPage, 1), 50);

        com.yokaiworks.kon_backend.forum.model.entity.ForumCategory category =
                forumRepository.findCategoryBySlug(categorySlug)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND, "Kategori bulunamadı: " + categorySlug));

        int offset = (page - 1) * perPage;
        int total  = forumRepository.countThreadsByCategory(category.id());
        List<ThreadData> threads = forumRepository.findThreadsByCategory(
                category.id(), sort, perPage, offset, viewerUserId);

        List<ThreadCardDto> dtos = threads.stream()
                .map(t -> toCardDto(t, findTags(t.id())))
                .toList();

        return PageResultDto.of(dtos, page, perPage, total);
    }

    @Override
    public PageResultDto<ThreadCardDto> getThreadsByMedia(int mediaId, int page,
                                                          int perPage, Long viewerUserId) {
        page    = Math.max(page, 1);
        perPage = Math.min(Math.max(perPage, 1), 50);
        int offset = (page - 1) * perPage;
        int total  = forumRepository.countThreadsByMedia(mediaId);

        List<ThreadData> threads = forumRepository.findThreadsByMedia(
                mediaId, perPage, offset, viewerUserId);

        List<ThreadCardDto> dtos = threads.stream()
                .map(t -> toCardDto(t, findTags(t.id())))
                .toList();

        return PageResultDto.of(dtos, page, perPage, total);
    }

    @Override
    public ThreadDetailDto getThread(Long threadId, Long viewerUserId) {
        ThreadData t = forumRepository.findThreadById(threadId, viewerUserId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Thread bulunamadı"));

        // View count artır
        forumRepository.incrementViewCount(threadId);

        return toDetailDto(t, findTags(threadId));
    }

    @Override
    @Transactional
    public ThreadDetailDto createThread(Long userId, CreateThreadDto dto) {
        // Kategori kontrolü
        com.yokaiworks.kon_backend.forum.model.entity.ForumCategory category =
                forumRepository.findCategoryBySlug(dto.categorySlug())
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND, "Kategori bulunamadı"));

        // Mod-only kategori kontrolü
        if (category.modOnlyPost()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Bu kategoride yalnızca moderatörler thread açabilir");
        }

        // Flair zorunluluğu
        if (category.requiresFlair() && dto.flairId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Bu kategoride flair seçimi zorunludur");
        }

        // Tag limiti
        if (dto.tags() != null && dto.tags().size() > 5) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "En fazla 5 anime etiketlenebilir");
        }

        Long threadId = forumRepository.createThread(
                category.id(), userId, dto.flairId(),
                dto.title(), dto.body(), dto.isSpoiler()
        );

        // Tag'leri ekle
        if (dto.tags() != null) {
            for (CreateThreadDto.MediaTagRequest tag : dto.tags()) {
                forumRepository.addThreadTag(threadId, tag.mediaId(), tag.episode());
            }
        }

        return getThread(threadId, userId);
    }

    @Override
    @Transactional
    public ThreadDetailDto updateThread(Long threadId, Long userId, CreateThreadDto dto) {
        ThreadData existing = forumRepository.findThreadById(threadId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Thread bulunamadı"));

        assertThreadOwner(existing, userId);
        assertThreadOpen(existing);

        forumRepository.updateThread(threadId, dto.flairId(), dto.title(), dto.body(), dto.isSpoiler());

        // Tag'leri güncelle
        if (dto.tags() != null) {
            forumRepository.removeThreadTags(threadId);
            for (CreateThreadDto.MediaTagRequest tag : dto.tags()) {
                forumRepository.addThreadTag(threadId, tag.mediaId(), tag.episode());
            }
        }

        return getThread(threadId, userId);
    }

    @Override
    public void deleteThread(Long threadId, Long userId, boolean isMod) {
        ThreadData thread = forumRepository.findThreadById(threadId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Thread bulunamadı"));

        if (!isMod) assertThreadOwner(thread, userId);

        forumRepository.softDeleteThread(threadId);
    }

    @Override
    public void lockThread(Long threadId, boolean lock) {
        forumRepository.findThreadById(threadId, null)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Thread bulunamadı"));
        forumRepository.updateThreadStatus(threadId, lock ? "LOCKED" : "OPEN");
    }

    @Override
    public void pinThread(Long threadId, boolean pin) {
        forumRepository.findThreadById(threadId, null)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Thread bulunamadı"));
        forumRepository.updateThreadPin(threadId, pin);
    }

    @Override
    public void likeThread(Long threadId, Long userId) {
        forumRepository.findThreadById(threadId, null)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Thread bulunamadı"));
        forumRepository.likeThread(threadId, userId);
    }

    @Override
    public void unlikeThread(Long threadId, Long userId) {
        forumRepository.unlikeThread(threadId, userId);
    }

    // -------------------------------------------------------------------------
    // Postlar
    // -------------------------------------------------------------------------

    @Override
    public PageResultDto<PostDto> getPosts(Long threadId, int page, int perPage, Long viewerUserId) {
        // Thread var mı kontrolü
        forumRepository.findThreadById(threadId, null)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Thread bulunamadı"));

        page    = Math.max(page, 1);
        perPage = Math.min(Math.max(perPage, 1), 50);
        int offset = (page - 1) * perPage;
        int total  = forumRepository.countPostsByThread(threadId);

        List<PostDto> dtos = forumRepository
                .findPostsByThread(threadId, perPage, offset, viewerUserId)
                .stream()
                .map(this::toPostDto)
                .toList();

        return PageResultDto.of(dtos, page, perPage, total);
    }

    @Override
    public PostDto createPost(Long threadId, Long userId, CreatePostDto dto) {
        ThreadData thread = forumRepository.findThreadById(threadId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Thread bulunamadı"));

        if ("LOCKED".equals(thread.status())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bu thread kilitli");
        }

        if ("DELETED".equals(thread.status())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Thread bulunamadı");
        }

        // Quote var mı kontrolü
        if (dto.quotePostId() != null) {
            forumRepository.findPostById(dto.quotePostId(), null)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "Alıntı yapılan post bulunamadı"));
        }

        Long postId = forumRepository.createPost(
                threadId, userId, dto.quotePostId(), dto.body(), dto.isSpoiler()
        );

        return forumRepository.findPostById(postId, userId)
                .map(this::toPostDto)
                .orElseThrow();
    }

    @Override
    public PostDto updatePost(Long postId, Long userId, CreatePostDto dto) {
        PostData post = forumRepository.findPostById(postId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Post bulunamadı"));

        assertPostOwner(post, userId);

        if (post.isDeleted()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Silinmiş post düzenlenemez");
        }

        forumRepository.updatePost(postId, dto.body(), dto.isSpoiler());

        return forumRepository.findPostById(postId, userId)
                .map(this::toPostDto)
                .orElseThrow();
    }

    @Override
    public void deletePost(Long postId, Long userId, boolean isMod) {
        PostData post = forumRepository.findPostById(postId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Post bulunamadı"));

        if (!isMod) assertPostOwner(post, userId);

        forumRepository.softDeletePost(postId);
    }

    @Override
    public void likePost(Long postId, Long userId) {
        forumRepository.findPostById(postId, null)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Post bulunamadı"));
        forumRepository.likePost(postId, userId);
    }

    @Override
    public void unlikePost(Long postId, Long userId) {
        forumRepository.unlikePost(postId, userId);
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    private void assertThreadOwner(ThreadData thread, Long userId) {
        if (!thread.userId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bu thread size ait değil");
        }
    }

    private void assertThreadOpen(ThreadData thread) {
        if ("LOCKED".equals(thread.status())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Kilitli thread düzenlenemez");
        }
        if ("DELETED".equals(thread.status())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Thread bulunamadı");
        }
    }

    private void assertPostOwner(PostData post, Long userId) {
        if (!post.userId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bu post size ait değil");
        }
    }

    private List<MediaTagDto> findTags(Long threadId) {
        return forumRepository.findTagsByThreadId(threadId)
                .stream()
                .map(t -> new MediaTagDto(
                        t.mediaId(), t.titleRomaji(), t.titleEnglish(),
                        t.coverImageMedium(), t.episode()
                ))
                .toList();
    }

    // -------------------------------------------------------------------------
    // Mapper'lar
    // -------------------------------------------------------------------------

    private ThreadCardDto toCardDto(ThreadData t, List<MediaTagDto> tags) {
        return new ThreadCardDto(
                t.id(), t.categorySlug(),
                new AuthorDto(t.userId(), t.username(), t.avatarUrl(), t.userRole()),
                t.flairId() != null ? new FlairDto(t.flairId(), t.flairName(), t.flairColor()) : null,
                t.title(), t.isPinned(), t.isSpoiler(), t.status(),
                t.postCount(), t.likeCount(), t.viewCount(),
                tags, t.isLiked(),
                t.lastPostAt(), t.createdAt()
        );
    }

    private ThreadDetailDto toDetailDto(ThreadData t, List<MediaTagDto> tags) {
        return new ThreadDetailDto(
                t.id(),
                new com.yokaiworks.kon_backend.forum.model.dto.ThreadDtos.CategoryDto(
                        t.categoryId(), t.categoryName(), t.categorySlug()),
                new AuthorDto(t.userId(), t.username(), t.avatarUrl(), t.userRole()),
                t.flairId() != null ? new FlairDto(t.flairId(), t.flairName(), t.flairColor()) : null,
                t.title(), t.body(), t.isPinned(), t.isSpoiler(), t.status(),
                t.postCount(), t.likeCount(), t.viewCount(),
                tags, t.isLiked(),
                t.createdAt(), t.updatedAt()
        );
    }

    private PostDto toPostDto(PostData p) {
        PostDto.QuoteDto quote = null;
        if (p.quotePostId() != null && p.quoteUsername() != null) {
            quote = new PostDto.QuoteDto(
                    p.quotePostId(), p.quoteUsername(), p.quoteBodyPreview()
            );
        }

        return new PostDto(
                p.id(), p.threadId(),
                new AuthorDto(p.userId(), p.username(), p.avatarUrl(), p.userRole()),
                quote, p.body(), p.isSpoiler(), p.isEdited(), p.isDeleted(),
                p.likeCount(), p.isLiked(),
                p.createdAt(), p.updatedAt()
        );
    }
}