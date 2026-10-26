package D.A.P.ERP.repo;

import D.A.P.ERP.entity.DepartmentMaster;
import D.A.P.ERP.entity.PlantUnitMaster;
import D.A.P.ERP.entity.UserMaster;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DepartmentMasterRepository extends JpaRepository<DepartmentMaster, Long> {

    // the plant unit and the head are shown in the response, so fetch them in the same query
    @EntityGraph(attributePaths = {"plantUnit", "head"})
    Optional<DepartmentMaster> findByUid(String uid);

    @EntityGraph(attributePaths = {"plantUnit", "head"})
    @Override
    List<DepartmentMaster> findAll();

    boolean existsByDepartmentNameIgnoreCase(String departmentName);

    boolean existsByPlantUnit(PlantUnitMaster plantUnit);

    boolean existsByHead(UserMaster head);
}
