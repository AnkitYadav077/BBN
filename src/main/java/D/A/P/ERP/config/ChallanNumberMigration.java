package D.A.P.ERP.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Renames the challans made before the prefixes changed: delivery challans from CH-n to OUT-n and
 * return challans from RC-n to IN-n, and the same numbers where saved bills copied them. The
 * number after the prefix is the row's id either way, so CH-7 becomes OUT-7.
 * <p>
 * Runs at every startup and only touches rows still holding an old number, so once a database has
 * been through it there is nothing left for it to do. It can be deleted when every database the
 * app runs against has started once with it. The audit log is history and keeps the old numbers.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChallanNumberMigration implements ApplicationRunner {

    private final JdbcTemplate jdbc;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        int outward = jdbc.update("update goods_outward set challan_no = concat('OUT-', id) where challan_no like 'CH-%'");
        int inward = jdbc.update("update goods_inward set challan_no = concat('IN-', id) where challan_no like 'RC-%'");
        // a bill keeps its own copy of the numbers it printed
        int billChallans = jdbc.update("""
                update bill_line set challan_no = concat('OUT-', substring(challan_no, 4))
                where challan_no like 'CH-%'""");
        int billReturns = jdbc.update("""
                update bill_line set remarks = concat('Returned IN-', substring(remarks, 13))
                where remarks like 'Returned RC-%'""");

        if (outward + inward + billChallans + billReturns > 0) {
            log.warn("Old challan numbers renamed: deliveryChallans={}, returnChallans={}, billRows={}, billReturnRows={}",
                    outward, inward, billChallans, billReturns);
        }
    }
}
