package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ItemTypeMasterCreateRequest(

        @NotBlank @Size(max = 100)
        String itemTypeName
) {
}
