package D.A.P.ERP.entity.core;

import D.A.P.ERP.entity.UserMaster;
import D.A.P.ERP.service.BaseService;
import com.github.f4b6a3.ulid.UlidCreator;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@MappedSuperclass
@Getter
@Setter
public abstract class BaseEntity extends LazyAuditable<UserMaster, Long> {

    @Column(nullable = false, unique = true, updatable = false, length = 64)
    private String uid;

    @PrePersist
    private void preCreate() {
        uid = UlidCreator.getUlid().toString();
        setCreatedDate(LocalDateTime.now());

        UserMaster current = BaseService.getCurrentUser();
        if (current != null) {
            setCreatedBy(current);
        }
    }

    @PreUpdate
    private void preUpdate() {
        setLastModifiedDate(LocalDateTime.now());

        UserMaster current = BaseService.getCurrentUser();
        if (current != null) {
            setLastModifiedBy(current);
        }
    }

    @Override
    public void setId(Long id) {
        super.setId(id);
    }
}
