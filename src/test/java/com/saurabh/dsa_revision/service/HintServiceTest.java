package com.saurabh.dsa_revision.service;

import com.saurabh.dsa_revision.client.GeminiClient;
import com.saurabh.dsa_revision.dto.HintResponse;
import com.saurabh.dsa_revision.dto.HintResponse.Source;
import com.saurabh.dsa_revision.entity.Difficulty;
import com.saurabh.dsa_revision.entity.GeneratedHint;
import com.saurabh.dsa_revision.entity.HintReference;
import com.saurabh.dsa_revision.entity.Problem;
import com.saurabh.dsa_revision.rag.HintRetriever;
import com.saurabh.dsa_revision.repository.GeneratedHintRepository;
import com.saurabh.dsa_revision.repository.HintReferenceRepository;
import com.saurabh.dsa_revision.repository.ProblemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class HintServiceTest {

    private final HintReferenceRepository refs = mock(HintReferenceRepository.class);
    private final ProblemRepository problems = mock(ProblemRepository.class);
    private final GeneratedHintRepository generated = mock(GeneratedHintRepository.class);
    private final GeminiClient gemini = mock(GeminiClient.class);

    private final HintReference twoSum = ref("Two Sum", "array, hashmap",
            "What value would complete the pair?", "Store seen values in a map.");
    private final HintRetriever retriever = new HintRetriever() {
        @Override public String name() { return "stub"; }
        @Override public List<HintReference> retrieve(Problem q, List<HintReference> corpus, int k) {
            return List.of(twoSum);
        }
    };

    private HintService service;

    @BeforeEach
    void setUp() {
        Problem p = new Problem();
        p.setId(7L);
        p.setTitle("Contains Duplicate");
        p.setTopic("array");
        p.setDifficulty(Difficulty.EASY);
        when(problems.findById(7L)).thenReturn(Optional.of(p));
        when(refs.findAll()).thenReturn(List.of(twoSum));
        when(generated.findByProblemIdAndLevel(anyLong(), anyInt())).thenReturn(Optional.empty());
        when(generated.findByProblemIdAndLevelLessThanOrderByLevelAsc(anyLong(), anyInt())).thenReturn(List.of());

        service = new HintService(refs, problems, generated, retriever, gemini);
    }

    @Test
    void generatesAndSavesHintFromGemini() {
        when(gemini.generate(anyString())).thenReturn("  Have you seen this number before?  ");

        HintResponse r = service.getHint(7L, 1);

        assertThat(r.source()).isEqualTo(Source.AI);
        assertThat(r.text()).isEqualTo("Have you seen this number before?");
        assertThat(r.related()).extracting(HintResponse.RelatedProblem::name).containsExactly("Two Sum");

        var saved = ArgumentCaptor.forClass(GeneratedHint.class);
        verify(generated).save(saved.capture());
        assertThat(saved.getValue().getLevel()).isEqualTo(1);
        assertThat(saved.getValue().getText()).isEqualTo("Have you seen this number before?");
    }

    @Test
    void servesCachedHintWithoutCallingGemini() {
        GeneratedHint cached = new GeneratedHint();
        cached.setLevel(2);
        cached.setText("Think about a set.");
        when(generated.findByProblemIdAndLevel(7L, 2)).thenReturn(Optional.of(cached));

        HintResponse r = service.getHint(7L, 2);

        assertThat(r.source()).isEqualTo(Source.CACHED);
        assertThat(r.text()).isEqualTo("Think about a set.");
        verifyNoInteractions(gemini);
    }

    @Test
    void higherLevelPromptIncludesEarlierHints() {
        GeneratedHint first = new GeneratedHint();
        first.setText("Have you seen this number before?");
        when(generated.findByProblemIdAndLevelLessThanOrderByLevelAsc(7L, 2)).thenReturn(List.of(first));
        when(gemini.generate(anyString())).thenReturn("Key insight: remember what you've seen.");

        service.getHint(7L, 2);

        var prompt = ArgumentCaptor.forClass(String.class);
        verify(gemini).generate(prompt.capture());
        assertThat(prompt.getValue())
                .contains("Hints already given")
                .contains("Have you seen this number before?")
                .contains("KEY INSIGHT");
    }

    @Test
    void fallsBackToReferenceHintWhenGeminiFailsAndDoesNotCacheIt() {
        when(gemini.generate(anyString()))
                .thenThrow(HttpClientErrorException.create(HttpStatus.TOO_MANY_REQUESTS, "quota", null, null, null));

        HintResponse r = service.getHint(7L, 1);

        assertThat(r.source()).isEqualTo(Source.REFERENCE);
        assertThat(r.text()).contains("Two Sum").contains("What value would complete the pair?");
        verify(generated, never()).save(any());
    }

    @Test
    void levelThreeFallbackUsesReferenceSolution() {
        when(gemini.generate(anyString())).thenThrow(new IllegalStateException("down"));

        assertThat(service.getHint(7L, 3).text()).contains("Store seen values in a map.");
    }

    @Test
    void clampsLevelToValidRange() {
        when(gemini.generate(anyString())).thenReturn("hint");

        assertThat(service.getHint(7L, 0).level()).isEqualTo(1);
        assertThat(service.getHint(7L, 9).level()).isEqualTo(3);
    }

    @Test
    void fallbackWithNoSimilarProblemsStillHelps() {
        assertThat(HintService.fallback(1, List.of())).contains("small example");
    }

    private static HintReference ref(String name, String tags, String hint, String solution) {
        HintReference h = new HintReference();
        h.setProblemName(name);
        h.setDifficulty("Easy");
        h.setTags(tags);
        h.setHintText(hint);
        h.setSolutionText(solution);
        return h;
    }
}
