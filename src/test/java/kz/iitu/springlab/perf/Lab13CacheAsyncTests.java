package kz.iitu.springlab.perf;

import kz.iitu.springlab.catalog.Book;
import kz.iitu.springlab.catalog.BookService;
import kz.iitu.springlab.web.Genre;
import kz.iitu.springlab.web.dto.BookResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.cache.CacheManager;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Lab13CacheAsyncTests {

    @Autowired
    private BookService bookService;

    @Autowired
    private CacheManager cacheManager;

    @Autowired
    private MockMvc mockMvc;

    @Test
    @WithMockUser(username = "admin", roles = {"USER", "ADMIN"})
    void bookServiceByIdCachesDtoAndUpdateEvicts() {
        var cache = cacheManager.getCache("books");
        assertThat(cache).isNotNull();
        cache.clear();

        BookResponse first = bookService.byId(1L);
        assertThat(first).isNotNull();
        assertThat(cache.get(1L)).isNotNull();
        assertThat(cache.get(1L).get()).isInstanceOf(BookResponse.class);

        Book update = new Book(first.title(), null, Genre.TECHNICAL, first.year());
        bookService.update(1L, update);

        assertThat(cache.get(1L)).isNull();
    }

    @Test
    void slowAndAsyncAndActuatorEndpointsWork() throws Exception {
        mockMvc.perform(get("/api/slow"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true))
                .andExpect(jsonPath("$.delayMs").value(250));

        mockMvc.perform(post("/api/async/recommendations/1").with(csrf()))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.accepted").value(true))
                .andExpect(jsonPath("$.bookId").value(1));

        mockMvc.perform(get("/actuator/caches"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cacheManagers").exists());
    }
}
