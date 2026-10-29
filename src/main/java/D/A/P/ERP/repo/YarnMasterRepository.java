package D.A.P.ERP.repo;

import D.A.P.ERP.entity.ColourMaster;
import D.A.P.ERP.entity.UnitMaster;
import D.A.P.ERP.entity.YarnGroupMaster;
import D.A.P.ERP.entity.YarnMaster;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface YarnMasterRepository extends JpaRepository<YarnMaster, Long> {

    // every link is shown in the response, so fetch them in the same query
    @EntityGraph(attributePaths = {"colour", "unit", "yarnGroup"})
    Optional<YarnMaster> findByUid(String uid);

    @EntityGraph(attributePaths = {"colour", "unit", "yarnGroup"})
    @Override
    List<YarnMaster> findAll();

    /**
     * Whether some other row already holds this exact combination. {@code excludeUid} is the row
     * being edited, so it cannot clash with itself; it is null when creating.
     * <p>
     * An optional link has to match null against null too: {@code e.unit = :unit} is never true
     * when both are missing, so two rows with no unit at all would not count as duplicates.
     */
    @Query("""
            select count(e) > 0 from YarnMaster e
            where lower(e.yarnName) = lower(:yarnName)
              and e.colour = :colour
              and ((:unit is null and e.unit is null) or e.unit = :unit)
              and ((:yarnGroup is null and e.yarnGroup is null) or e.yarnGroup = :yarnGroup)
              and (:excludeUid is null or e.uid <> :excludeUid)
            """)
    boolean existsDuplicate(String yarnName,
                            ColourMaster colour,
                            UnitMaster unit,
                            YarnGroupMaster yarnGroup,
                            String excludeUid);

    boolean existsByCodeIgnoreCase(String code);

    // the masters this points at check these before letting a row be deleted

    boolean existsByColour(ColourMaster colour);

    boolean existsByUnit(UnitMaster unit);

    boolean existsByYarnGroup(YarnGroupMaster yarnGroup);
}
