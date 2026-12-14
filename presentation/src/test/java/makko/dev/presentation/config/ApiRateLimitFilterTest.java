package makko.dev.presentation.config;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class ApiRateLimitFilterTest {

    @Test
    @DisplayName("Vuot gioi han request API thi tra 429")
    void blocksWhenRateExceeded() throws Exception {
        ApiRateLimitFilter filter = new ApiRateLimitFilter(true, 2, 60);
        FilterChain chain = mock(FilterChain.class);

        MockHttpServletRequest req1 = new MockHttpServletRequest("GET", "/api/v1/actors");
        req1.setRemoteAddr("127.0.0.1");
        MockHttpServletResponse res1 = new MockHttpServletResponse();
        filter.doFilter(req1, res1, chain);

        MockHttpServletRequest req2 = new MockHttpServletRequest("GET", "/api/v1/actors");
        req2.setRemoteAddr("127.0.0.1");
        MockHttpServletResponse res2 = new MockHttpServletResponse();
        filter.doFilter(req2, res2, chain);

        MockHttpServletRequest req3 = new MockHttpServletRequest("GET", "/api/v1/actors");
        req3.setRemoteAddr("127.0.0.1");
        MockHttpServletResponse res3 = new MockHttpServletResponse();
        filter.doFilter(req3, res3, chain);

        verify(chain, times(2)).doFilter(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
        assertThat(res3.getStatus()).isEqualTo(429);
    }

    @Test
    @DisplayName("Khong chan tim kiem Internet: request dai, da bi gioi han boi quota provider")
    void skipsInternetSearchPath() throws Exception {
        ApiRateLimitFilter filter = new ApiRateLimitFilter(true, 1, 60);
        FilterChain chain = mock(FilterChain.class);

        for (int i = 0; i < 3; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/v1/internet-search/snippets/1307");
            req.setRemoteAddr("127.0.0.1");
            MockHttpServletResponse res = new MockHttpServletResponse();
            filter.doFilter(req, res, chain);
            assertThat(res.getStatus()).isEqualTo(200);
        }

        verify(chain, times(3)).doFilter(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    @DisplayName("Khong ap dung cho duong dan ngoai /api")
    void skipsNonApiPath() throws Exception {
        ApiRateLimitFilter filter = new ApiRateLimitFilter(true, 1, 60);
        FilterChain chain = mock(FilterChain.class);

        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/index.html");
        req.setRemoteAddr("127.0.0.1");
        MockHttpServletResponse res = new MockHttpServletResponse();
        filter.doFilter(req, res, chain);

        verify(chain, times(1)).doFilter(req, res);
        assertThat(res.getStatus()).isEqualTo(200);
    }
}
