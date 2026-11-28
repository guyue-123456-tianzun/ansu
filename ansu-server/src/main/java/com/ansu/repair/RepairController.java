package com.ansu.repair;

import java.util.List;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.ansu.auth.UserPrincipal;
import com.ansu.common.Result;

/** 报修工单：学生提交与评价；宿管/维修接单、处理、完成。 */
@RestController
public class RepairController {

    private final RepairService repairService;

    public RepairController(RepairService repairService) {
        this.repairService = repairService;
    }

    @PostMapping("/api/student/repairs")
    public Result<Map<String, Object>> create(@RequestBody RepairService.CreateRequest request,
                                              @AuthenticationPrincipal UserPrincipal principal) {
        requireStudent(principal);
        return Result.ok(repairService.create(principal, request));
    }

    @GetMapping("/api/student/repairs")
    public Result<List<Map<String, Object>>> mine(@AuthenticationPrincipal UserPrincipal principal) {
        requireStudent(principal);
        return Result.ok(repairService.listMine(principal.dormId()));
    }

    @PostMapping(value = "/api/student/repairs/{id}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<Map<String, Object>> uploadPhoto(@PathVariable long id,
                                                   @RequestPart("file") MultipartFile file,
                                                   @AuthenticationPrincipal UserPrincipal principal) {
        requireStudent(principal);
        return Result.ok(repairService.attachPhoto(id, principal, file));
    }

    @PostMapping("/api/student/repairs/{id}/rate")
    public Result<Map<String, Object>> rate(@PathVariable long id,
                                            @RequestBody RepairService.RateRequest request,
                                            @AuthenticationPrincipal UserPrincipal principal) {
        requireStudent(principal);
        return Result.ok(repairService.rate(id, principal, request));
    }

    @GetMapping("/api/repair/tickets")
    public Result<List<Map<String, Object>>> myTickets(@AuthenticationPrincipal UserPrincipal principal) {
        requireStaff(principal);
        return Result.ok(repairService.listForWorker(principal.id()));
    }

    @PostMapping("/api/repair/{id}/start")
    public Result<Map<String, Object>> workerStart(@PathVariable long id,
                                                   @AuthenticationPrincipal UserPrincipal principal) {
        requireStaff(principal);
        return Result.ok(repairService.start(id, principal));
    }

    @PostMapping("/api/repair/{id}/done")
    public Result<Map<String, Object>> workerDone(@PathVariable long id,
                                                  @RequestBody(required = false) RepairService.DoneRequest request,
                                                  @AuthenticationPrincipal UserPrincipal principal) {
        requireStaff(principal);
        return Result.ok(repairService.done(id, request, principal));
    }

    @GetMapping("/api/manager/repairs")
    public Result<List<Map<String, Object>>> list(@RequestParam(required = false) String status,
                                                  @AuthenticationPrincipal UserPrincipal principal) {
        requireStaff(principal);
        return Result.ok(repairService.listManager(status));
    }

    @GetMapping("/api/manager/repairs/stats")
    public Result<Map<String, Object>> stats(@AuthenticationPrincipal UserPrincipal principal) {
        requireStaff(principal);
        return Result.ok(repairService.stats());
    }

    @PostMapping("/api/manager/repairs/{id}/dispatch")
    public Result<Map<String, Object>> dispatch(@PathVariable long id,
                                                @AuthenticationPrincipal UserPrincipal principal) {
        requireStaff(principal);
        return Result.ok(repairService.dispatch(id));
    }

    @PostMapping("/api/manager/repairs/{id}/accept")
    public Result<Map<String, Object>> accept(@PathVariable long id,
                                              @AuthenticationPrincipal UserPrincipal principal) {
        requireStaff(principal);
        return Result.ok(repairService.accept(id, principal));
    }

    @PostMapping("/api/manager/repairs/{id}/start")
    public Result<Map<String, Object>> start(@PathVariable long id,
                                             @AuthenticationPrincipal UserPrincipal principal) {
        requireStaff(principal);
        return Result.ok(repairService.start(id, principal));
    }

    @PostMapping("/api/manager/repairs/{id}/done")
    public Result<Map<String, Object>> done(@PathVariable long id,
                                            @RequestBody(required = false) RepairService.DoneRequest request,
                                            @AuthenticationPrincipal UserPrincipal principal) {
        requireStaff(principal);
        return Result.ok(repairService.done(id, request, principal));
    }

    private void requireStudent(UserPrincipal principal) {
        if (principal == null || !"student".equals(principal.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "需要学生身份");
        }
    }

    private void requireStaff(UserPrincipal principal) {
        if (principal == null || !List.of("manager", "admin", "repair").contains(principal.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "需要宿管、管理员或维修工角色");
        }
    }
}
