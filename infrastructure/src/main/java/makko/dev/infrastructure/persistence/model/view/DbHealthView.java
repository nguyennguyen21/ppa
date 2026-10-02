package makko.dev.infrastructure.persistence.model.view;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "v_db_health")
@Getter
@Setter
@NoArgsConstructor
public class DbHealthView {

    @Id
    @Column(name = "metric", length = 50)
    private String metric;

    @Column(name = "value", columnDefinition = "CHAR")
    private String value;
}