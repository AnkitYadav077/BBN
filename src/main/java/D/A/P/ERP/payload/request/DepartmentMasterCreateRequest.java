package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DepartmentMasterCreateRequest(

        @NotBlank @Size(max = 100)
        @Pattern(regexp = "^\s*[A-Za-z][A-Za-z0-9 &()./'-]*$",
                message = "must start with a letter and contain only letters, digits, spaces and & ( ) . / ' -")
        String departmentName,

        @Size(min = 1, max = 64)
        String plantUnitUid,

        @Size(min = 1, max = 64)
        String headUid
) {
}
