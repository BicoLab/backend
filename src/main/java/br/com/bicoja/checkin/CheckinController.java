package br.com.bicoja.checkin;

import br.com.bicoja.checkin.dto.CheckinResponse;
import br.com.bicoja.shared.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequestMapping("/api/jobs/{id}")
public class CheckinController {

    private final CheckinService checkinService;

    public CheckinController(CheckinService checkinService) {
        this.checkinService = checkinService;
    }

    @PostMapping(path = "/checkin", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CheckinResponse checkIn(@PathVariable UUID id,
                                   @RequestParam(required = false) Double lat,
                                   @RequestParam(required = false) Double lng,
                                   @RequestParam(required = false) Double accuracy,
                                   @RequestParam(required = false) MultipartFile photo) {
        return CheckinResponse.from(checkinService.checkIn(CurrentUser.id(), id, lat, lng, accuracy, photo));
    }

    @PostMapping("/checkin-photo/accept")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void acceptPhoto(@PathVariable UUID id) {
        checkinService.reviewPhoto(CurrentUser.id(), id, true);
    }

    @PostMapping("/checkin-photo/reject")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void rejectPhoto(@PathVariable UUID id) {
        checkinService.reviewPhoto(CurrentUser.id(), id, false);
    }
}
