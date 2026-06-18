package host.muspelheim.imageapi.web;

import host.muspelheim.imageapi.image.ImageService;
import host.muspelheim.imageapi.image.ProcessedImage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "app.api-keys[0].key=test-key",
        "app.api-keys[0].plan=free",
        "app.api-keys[0].monthly-limit=100"
})
class OptimizeControllerTest {

    @Autowired
    MockMvc mvc;

    // ImageService is mocked so the tests don't need libvips installed.
    @MockitoBean
    ImageService imageService;

    private MockMultipartFile sampleFile() {
        return new MockMultipartFile("file", "in.png", "image/png", new byte[]{1, 2, 3, 4});
    }

    @Test
    void rejectsMissingApiKey() throws Exception {
        mvc.perform(multipart("/v1/optimize").file(sampleFile()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsBadFormat() throws Exception {
        mvc.perform(multipart("/v1/optimize")
                        .file(sampleFile())
                        .header("X-API-Key", "test-key")
                        .param("format", "gif"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void optimizesValidRequest() throws Exception {
        when(imageService.optimize(any(), any()))
                .thenReturn(new ProcessedImage(new byte[]{9, 8, 7}, "image/webp"));

        mvc.perform(multipart("/v1/optimize")
                        .file(sampleFile())
                        .header("X-API-Key", "test-key")
                        .param("width", "800")
                        .param("format", "webp"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/webp"));
    }
}
