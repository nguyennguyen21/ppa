package makko.dev.application.service.ml.dataset;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NestedValidationSplitterTest {

    @Test
    void splitByGroupKeepsBothPartitionsNonEmptyWhenGroupSizesAreSkewed() {
        List<String> groups = List.of("small", "large", "large", "large", "large", "large");

        NestedValidationSplitter.Split split =
                NestedValidationSplitter.splitByGroup(groups, 0.8, 42L);

        assertThat(split.fitIndices).isNotEmpty();
        assertThat(split.validationIndices).isNotEmpty();
        assertThat(split.fitIndices).doesNotContainAnyElementsOf(split.validationIndices);
        assertThat(split.fitIndices.size() + split.validationIndices.size()).isEqualTo(groups.size());
        List<String> fitGroups = split.fitIndices.stream().map(groups::get).distinct().toList();
        List<String> validationGroups = split.validationIndices.stream().map(groups::get).distinct().toList();
        assertThat(fitGroups).hasSize(1);
        assertThat(validationGroups).hasSize(1);
        assertThat(fitGroups).doesNotContainAnyElementsOf(validationGroups);
        assertThat(fitGroups).containsAnyOf("small", "large");
        assertThat(validationGroups).containsAnyOf("small", "large");
    }

    @Test
    void splitByGroupRejectsSingleIndependentGroupWithClearMessage() {
        assertThatThrownBy(() -> NestedValidationSplitter.splitByGroup(
                List.of("assignment-1", "assignment-1", "assignment-1", "assignment-1"), 0.5, 42L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("it nhat 2 assignment doc lap");
    }

    @Test
    void splitByGroupKeepsEveryAssignmentEntirelyInOnePartition() {
        List<String> groups = List.of("A", "A", "A", "B", "B", "C", "C", "C", "C");

        NestedValidationSplitter.Split split =
                NestedValidationSplitter.splitByGroup(groups, 0.4, 7L);

        List<String> fitGroups = split.fitIndices.stream().map(groups::get).distinct().toList();
        List<String> validationGroups = split.validationIndices.stream().map(groups::get).distinct().toList();
        assertThat(fitGroups).doesNotContainAnyElementsOf(validationGroups);
        assertThat(split.fitIndices).isNotEmpty();
        assertThat(split.validationIndices).isNotEmpty();
    }
}
