package ma.kochini.nutrition.diary;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import ma.kochini.common.security.CurrentUser;
import ma.kochini.nutrition.diary.DiaryDtos.AddEntry;
import ma.kochini.nutrition.diary.DiaryDtos.CopyRequest;
import ma.kochini.nutrition.diary.DiaryDtos.EntryDto;
import ma.kochini.nutrition.diary.DiaryDtos.UpdateEntry;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The caller's food diary. */
@RestController
@RequestMapping("/api/diary")
public class DiaryController {
    private final DiaryService diary;

    public DiaryController(DiaryService diary) {
        this.diary = diary;
    }

    private static UUID me(Jwt jwt) {
        return CurrentUser.from(jwt).id();
    }

    @GetMapping
    public List<EntryDto> day(@AuthenticationPrincipal Jwt jwt, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return diary.day(me(jwt), date).stream().map(EntryDto::of).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EntryDto add(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AddEntry body) {
        return EntryDto.of(diary.add(me(jwt), body));
    }

    @PatchMapping("/{id}")
    public EntryDto update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @Valid @RequestBody UpdateEntry body) {
        return EntryDto.of(diary.updateQty(me(jwt), id, body.qty()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        diary.delete(me(jwt), id);
    }

    @PostMapping("/copy")
    public List<EntryDto> copy(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CopyRequest body) {
        return diary.copy(me(jwt), body.from(), body.to(), body.slot()).stream().map(EntryDto::of).toList();
    }
}
