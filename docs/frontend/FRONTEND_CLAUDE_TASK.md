# Performance Tracker frontend: align everything with the backend

**This file is a complete work order for the frontend developer and their Claude.** It contains every backend API, field, rule and error, plus the differences found in the live frontend. Nothing else is needed to start.

Source: backend `main` at `f16d9e9` (live in production since 2026-12-31) and the live frontend build `main.2efb6ec9.js`, checked the same day.

## 0. Instructions for Claude

You are working in the **frontend** repository. Goal: the UI supports everything the backend supports, follows the same rules, and shows nothing the backend doesn't have.

1. Read this whole file first. Then read the frontend's API client, role/permission file, and each page before changing it.
2. Compare the source code with section 2. The list was made from the **live build**, so the source may already be ahead. Skip what is done; don't build it twice.
3. Work through the phases in section 3 in order. Keep each phase in its own commit.
4. Reuse the existing components, dialogs, tables, toasts and styles. Don't redesign pages and don't break what works.
5. Use the exact paths, fields and types from section 8. Never guess a field. If something seems missing, check Swagger (section 1); if it isn't there, the backend doesn't have it, so list it as a question instead of inventing it.
6. The backend is the source of truth. If the frontend and this file disagree, change the frontend. Don't change backend behaviour or work around it.
7. After each phase, run the project's lint, tests and production build, and fix what fails.
8. Test against the **dev** backend only. Never create, change or delete test data in production.
9. Don't deploy, and don't push to the main branch unless the developer asks.
10. At the end, go through the checklists in sections 8 and 9 and report: what is done, what was already done, what was not done and why, and what was tested with which role.

## 1. Basics

| | Development | Production |
|---|---|---|
| API | `http://192.168.0.120:8080` | `https://api-performance.rishikirti.com` |
| Keycloak | `http://192.168.0.120:8081`, realm `rkt` | `https://auth-performance.rishikirti.com`, realm `rkt` |
| Swagger | `http://192.168.0.120:8080/swagger-ui.html` | Closed |
| API description (JSON) | `http://192.168.0.120:8080/v3/api-docs` | Closed |

- The dev backend isn't always running. Ask the backend team to start it; check `/actuator/health`.
- The production login uses the Keycloak client `performance-tracker-frontend`. Keep the existing Keycloak client settings.
- Read the API and Keycloak URLs from environment settings. Never hard-code them in a page.
- Send `Authorization: Bearer <token>` on every request, and `Content-Type: application/json` when there is a body.
- Roles are in the token under `resource_access["performance-tracker"].roles`: `ADMIN`, `HR_ADMIN`, `MANAGER`, `EMPLOYEE`. A user can have several; the highest one decides.
- In this file **Admins** means `ADMIN` **and** `HR_ADMIN`. The backend gives both the same rights everywhere.

**Using Swagger:** log in to the dev frontend, copy the token from any API request in the browser's Network tab (the part after `Bearer `), click **Authorize** in Swagger and paste it. "Try it out" changes real data in the dev database.

### Two response shapes

| Shape | Modules | Read |
|---|---|---|
| Wrapped: `{ success, status, message, data, timestamp }` | departments, designations, department-designations, employees | `response.data.data` |
| Not wrapped | projects, project-departments, project-kras, project-kpas, project-kpa-employees, project-kpa-tasks, users, keycloak, enums, security | `response.data` |

`204 No Content` has **no body**: don't read or parse one. It is returned by every `DELETE`, and by activate/deactivate of projects, project-departments, KRAs, KPAs, assignments and tasks. Reload the record or list afterwards.

### Paging, sorting, filtering

- Paged lists take `page` (starts at **0**), `size` (default **20**) and `sort=field,asc` or `field,desc`. Rows are in `content`, the full count is in `totalElements`.
- Not paged, plain arrays: `/departments`, `/users`, `/users/roles`, `/keycloak/users`, `/enums/*`, `available-statuses`.
- **Without `size` you only get 20 rows.** Dropdowns, counters and joins need all rows: send `size=1000`, and if `totalElements` is larger than the rows received, load the next pages too.
- `activeOnly` defaults to `false`, which returns active and inactive rows.
- `sort` accepts field names of the record; an unknown field returns 400.
- `search` ignores upper/lower case and matches part of the text. Employees: first name, last name, email. Projects, KRAs, KPAs and tasks: name and description. First and last name together ("Asha Rao") doesn't match, because each field is searched separately. Employee codes use `employeeCode=`.
- Dates are `YYYY-MM-DD`.

### How updates treat empty values

| You send | Result |
|---|---|
| Field missing or `null` | Stays as it is, for `PATCH` and `PUT` |
| `"description": ""` | Clears the description |
| `"phone": ""` | Clears the phone |
| `"lastName": ""` | Allowed; some people have one name |
| A date as `null` | Stays as it is. A saved date can be changed but **not cleared**, so don't offer "clear" |
| An empty or blank name | Never send it; validate in the form. The API returns 400, except KRA and task updates, which keep the old name |

## 2. What is missing or wrong in the live frontend

**Already in the live build; keep it:** real KRA/KPA progress from tasks, "Not started", the assignments join, unassign/re-assign, task edit/remove/restore, project status changes, project department management, Keycloak sync/verify/list, department-designation links, and token refresh with a retry on 401.

### 2.1 Wrong behaviour to fix

| # | Problem in the live build | Correct behaviour |
|---|---|---|
| 1 | The "Delete employee / department / designation / project" dialogs call `PATCH .../deactivate/{id}` and then say "deleted successfully". Nothing is deleted | Rename these to **Deactivate**, with matching title, button and message. Add a separate real **Delete** (phase 3) |
| 2 | Editing an employee sends `departmentDesignationIds` with only **one** id. The API replaces the whole list, so an employee with several designations **loses the others** | Use a multi-select filled from the employee, and send all ids, or leave the field out when it wasn't changed |
| 3 | The Users page and "manage users" are limited to `ADMIN` | Allow `HR_ADMIN` too |
| 4 | Managers can't edit their own department or its employees; those buttons are for Admins only | Allow managers, for their **own** department only (section 4) |
| 5 | "Create task" is only offered to `EMPLOYEE` | Admins and managers may create tasks too, for the assignments they can see |
| 6 | `GET /projects` is called without `size` in several places, and `/project-departments` with `size=20` for the KRA form | Only the first 20 rows are loaded, so dropdowns and counts can be incomplete. Load all rows |
| 7 | The profile page shows the name from the login token | Use `GET /employees/me`. The token keeps the old name after an edit |
| 8 | About 36 `console.log` calls print API data, including employee details, in production | Remove them |
| 9 | Department, designation, employee and user forms use `PUT` | Use `PATCH` with only the changed fields. `PUT` still works but needs every required field |

### 2.2 APIs the live build doesn't use: 39 of 99

| Group | APIs |
|---|---|
| Permanent delete (11) | `DELETE /{module}/delete/{id}` for all 11 modules |
| Partial update (7) | `PATCH /{module}/update/{id}` for departments, designations, department-designations, employees, users, project-departments, project-kpa-employees |
| Own profile (3) | `GET /employees/me`, `PATCH /employees/me`, `PATCH /employees/me/phone` |
| Photos (5) | `GET`, `PUT`, `DELETE /employees/{employeeId}/photo`, `PUT`, `DELETE /employees/me/photo` |
| Lookups (2) | `GET /users/roles`, `GET /enums/project-statuses` |
| One record (11) | `GET /{module}/{id}` for all 11 modules |

The 11 modules: `departments`, `designations`, `department-designations`, `employees`, `users`, `projects`, `project-departments`, `project-kras`, `project-kpas`, `project-kpa-employees`, `project-kpa-tasks`.

## 3. Work plan

### Phase 1: shared foundation

- [ ] One API client with the base URL from the environment, the token, and the existing 401 retry.
- [ ] One helper that returns rows for both response shapes, and one that loads **all pages**.
- [ ] One error helper that always shows the backend's `message`, and puts `validationErrors` next to the form fields (section 6).
- [ ] One permission helper with the rules from section 4, used by every page. It needs the user's own employee record: load `GET /employees/me` once after login.
- [ ] Helpers that send only the changed fields, and that handle 204 without parsing.
- [ ] A reusable **Deactivate** dialog and a separate **Delete permanently** dialog (section 5).
- [ ] Fix the wrong behaviour 6 and 8 from section 2.1.

```js
// Load every page of a paged list, for both response shapes.
async function fetchAll(url, params = {}) {
  const size = 1000;
  const rows = [];
  for (let page = 0; ; page += 1) {
    const { data } = await api.get(url, { params: { ...params, page, size } });
    const body = data?.content ? data : data.data; // unwrapped or wrapped
    rows.push(...body.content);
    if (body.last || body.content.length === 0) return rows;
  }
}

// Only the fields the user really changed.
const changedFields = (before, after) =>
  Object.fromEntries(
    Object.entries(after).filter(
      ([key, value]) => JSON.stringify(value) !== JSON.stringify(before[key])
    )
  );
```

If nothing changed, close the form without a request. Compare trimmed text and treat `null` and `""` as equal for `phone`, `description` and `lastName`.

### Phase 2: own profile (every role)

- [ ] The profile page reads `GET /employees/me`; the header name does too.
- [ ] "Edit profile" with **first name, last name and phone only**, saved with `PATCH /employees/me`.
- [ ] Email, employee code, department, designations, joining date and status are read-only.
- [ ] After saving, update the name in the header without a new login.
- [ ] If `GET /employees/me` returns 403 because the login has no employee record, show the message and hide "Edit profile".

`PATCH /employees/me/phone` does the same for the phone alone. Use it for a phone-only quick edit, or note in the report that `PATCH /employees/me` covers it.

### Phase 3: update and delete in every module

For each module: an **Edit** form with the fields from section 7, **Deactivate/Activate**, and for Admins **Delete permanently**.

- [ ] Departments
- [ ] Designations
- [ ] Department-designation links
- [ ] Employees (with multi-select designations)
- [ ] Users (roles from `GET /users/roles`)
- [ ] Projects
- [ ] Project departments
- [ ] KRAs
- [ ] KPAs
- [ ] KPA assignments
- [ ] Tasks

### Phase 4: roles

- [ ] Apply section 4 to every page, menu item, button and route.
- [ ] Fix the wrong behaviour 3, 4 and 5 from section 2.1.

### Phase 5: details and lookups

- [ ] Detail pages, edit forms and deep links load `GET /{module}/{id}` instead of searching a loaded list. They then show current data, and handle 403 and 404.
- [ ] The project status filter uses `GET /enums/project-statuses`; task statuses use `GET /enums/task-statuses`.
- [ ] Lists offer the server-side filters from section 8.

### Phase 6: check

- [ ] Section 9 with an employee, a manager, an HR admin and an admin login, against dev.

## 4. Who may do what

| | Employee | Manager | Admins |
|---|---|---|---|
| Edit own name and phone | Yes | Yes | Yes |
| Create tasks, and change the status of tasks | **Own** assignments only | Own department | All |
| Edit task name/description; deactivate, activate a task | No | Own department | All |
| Create, edit, deactivate, activate KRAs and KPAs | No | Own department | All |
| Assign, change, unassign, re-assign employees to KPAs | No | Own department | All |
| Edit a department (name, description) | No | Own department | All |
| Edit employees | No | Own department, with limits below | All |
| Change a department-designation link | No | Own department | All |
| Create, activate, deactivate departments, employees, links | No | No | All |
| Designations, projects, project departments, users, Keycloak | View only what the API returns; users and Keycloak not at all | Same as employee | All |
| **Delete permanently, any module** | No | No | All |

**Manager limits**

- The manager's department is `data.department.id` from `GET /employees/me`.
- They can't move an employee to another department, so offer only designations of their own department.
- On their **own** record they can't change designations or joining date. Lock those fields.
- They can't change a KRA's **department**. Show it read-only; the project may change, but only to projects from `GET /project-departments?departmentId={own}&activeOnly=true`.
- Filtering a list by another department returns 403, so offer only their own department in filters.

**What each role receives from the lists.** The backend filters; show what it returns and don't filter by role again.

| List | Employee | Manager | Admins |
|---|---|---|---|
| Employees | Only themselves | Own department | All |
| Projects, project departments | Where they have an active assignment | Own department's | All |
| KRAs | All in their department, plus any they're assigned to | Own department | All |
| KPAs | Only those they're actively assigned to | Own department | All |
| Assignments | Only their own | Own department | All |
| Tasks | Only their own, from active assignments | Own department | All |
| Departments, designations, links | All | All | All |
| Users, Keycloak | 403: don't call | 403: don't call | All |

`employeeId` filters are ignored for employees. Hide buttons a role can't use, but still handle 403, because rights can change while a page is open.

## 5. Deactivate and delete

They are two different actions. Offer both, and make **Deactivate** the normal one.

| | Deactivate | Delete permanently |
|---|---|---|
| Call | `PATCH .../deactivate/{id}`, undo with `/activate/{id}` | `DELETE .../delete/{id}` |
| Effect | Inactive, can be restored | Removed from the database for good |
| Confirm text | "Deactivate {name}? You can activate it again later." | "Permanently delete {name}? This can't be undone." |
| Success message | "{Name} deactivated" | "{Name} deleted" |

**Delete rules**

- Success is **204 without a body**. Remove the row or reload the list, and reload counts that depend on it.
- **409 with `errorCode` `GEN-003`** means the record is still in use. Nothing was deleted. Keep the dialog open and show `message` in full, because it says what to remove first.
- 404 means someone else already deleted it: reload the list.
- Disable the button while the request runs.
- Inactive records count as "in use" too, except unassigned KPA assignments (see below).

```json
{
  "timestamp": "2026-12-31T15:10:00",
  "status": 409,
  "error": "Conflict",
  "errorCode": "GEN-003",
  "message": "KRA cannot be deleted because it is still in use (KPAs: 3). Move or delete these records first; inactive ones count too.",
  "path": "/project-kras/delete/24",
  "traceId": "..."
}
```

| To delete | First remove |
|---|---|
| Task | Nothing. The assignment's progress is recalculated |
| KPA assignment | Its tasks |
| **KPA** | Unassign all employees, and delete all its tasks |
| KRA | Its KPAs |
| Project department | Its KRAs |
| Project | Its project departments |
| User | Nothing. The user can't log in any more |
| Employee | Their KPA assignments (also inactive ones) and their user account |
| Department-designation link | Its employees |
| Designation | Its department links |
| Department | Its designation links, project links and employees |

**Deleting a KPA**

1. Unassign every employee with `PATCH /project-kpa-employees/deactivate/{assignmentId}`.
2. Delete the KPA. Its unassigned rows are removed with it, so don't delete them separately.
3. If it still has tasks, also inactive ones or tasks of unassigned employees, the answer is 409 with, for example, `assigned employees: 0, tasks: 1`. Offer two choices: delete those tasks, or deactivate the KPA to keep the history.

**Users and employees**

- Deactivating an employee also blocks their login; activating restores it. Their KPA assignments are kept.
- Deleting a user blocks the login but keeps the Keycloak account and the employee. "Sync users" can create the user again.
- Nobody can delete their own user account (400). Hide **Deactivate** and **Delete** on the logged-in user's own employee and user records: the backend doesn't stop admins from deactivating themselves, and that locks them out.

**Deactivating doesn't cascade.** Deactivating a project leaves its KRAs, KPAs and tasks active. Activating needs active parents: a KRA needs its project and project department, a KPA its KRA, an assignment its KPA and employee, a task its KPA and assignment.

## 6. Errors

Always show the backend's `message`. Don't replace it with a general text.

```json
{
  "timestamp": "...", "status": 400, "error": "Bad Request", "errorCode": "VAL-001",
  "message": "Validation failed.", "path": "/employees/me", "traceId": "...",
  "validationErrors": { "phone": "..." }
}
```

| Status | Meaning | UI |
|---|---|---|
| 400 | Invalid input or a business rule | `validationErrors` next to the fields, otherwise `message` |
| 401 | Not logged in, or the token expired | Refresh the token once and retry, then go to login |
| 403 | Not allowed, account deactivated, or no employee linked | Show `message`. Don't log the user out |
| 404 | Doesn't exist | Show `message`, reload the list |
| 409 | Duplicate, still in use (`GEN-003`), or changed by someone else | Show `message`, keep the form open |
| 500 | Unexpected | Show `message`; it contains the trace ID for support |
| 502 (`KEYCLOAK-001`) | The login server failed; nothing was saved | Show `message` and offer "Try again" |

401 responses, the 403 for a deactivated account and some other 403s have the short form `{ "success": false, "status": ..., "message": "..." }`, without `errorCode`.

| `errorCode` | Meaning |
|---|---|
| `VAL-001` | Field validation failed, see `validationErrors` |
| `GEN-001` | Invalid request or business rule; projects, KRAs, KPAs, assignments and tasks use it for all their errors, so use the status and `message` |
| `GEN-002` | Unexpected server error |
| `GEN-003` | Still in use |
| `AUTH-001`, `AUTH-002` | Not logged in, not allowed |
| `DEPT-001` to `DEPT-004` | Department: not found, already exists, already active, already inactive |
| `DESG-001` to `DESG-004` | Designation: the same four. `DESG-004` with status 404 means the department-designation link wasn't found |
| `DEPT_DESG-001` to `DEPT_DESG-003` | Link: already active, already inactive, already exists |
| `EMP-001`, `EMP-003`, `EMP-004` | Employee not found, code already used, email already used |
| `EMP-005`, `EMP-006` | Employee already active, already inactive: reload the record |
| `EMP-007` | The employee has no photo: show the initials |
| `USER-001`, `ROLE-001` | User not found, role not found |
| `KEYCLOAK-001` | Login server failed |

**"CORS error" in the console** usually isn't one. The backend allows `GET`, `POST`, `PUT`, `PATCH` and `DELETE` from the dev and production sites, also on error responses. Check that the backend is running (`/actuator/health`), that the base URL is right (`localhost` means the computer the browser runs on), and that the page doesn't call the API through another domain. Don't add a proxy or `no-cors`.

## 7. Rules per module

### Departments

- Create and edit: `departmentName` (required, at most 150, unique), `description` (at most 500). The backend creates `departmentCode`; show it read-only.
- A manager sees **Edit** only on their own department.

### Designations

- `designationName` (required, at most 150, unique), `description` (at most 500). On create, optional `departmentIds` links it to departments directly.
- `departmentIds` and `departmentDesignationIds` in the response are parallel lists: same position, same link.

### Department-designation links

- A link connects one department and one designation. **Employees point to the link id**, not to the designation id.
- A link can only be changed while no employee uses it (409 otherwise). A link that already exists returns 409.
- Fill designation pickers with `GET /department-designations?departmentId={id}&activeOnly=true`, value = link `id`, label = `designationName`.

### Employees

- Create: `employeeCode` (number, unique), `firstName` (required, at most 100), `email` (required, valid, at most 150, unique), `departmentDesignationIds` (at least one); optional `lastName` (at most 100), `phone`, `joiningDate`.
- Edit: `firstName`, `lastName`, `phone`, `joiningDate`, `departmentDesignationIds`. **Code and email can't be changed**: show them read-only.
- `departmentDesignationIds` **replaces the whole list**, and all ids must belong to **one department**. Load the employee's current links before editing: the response has designation ids, not link ids, so match them with `GET /department-designations?departmentId={employee.department.id}`.
- Phone: 7 to 15 digits with an optional `+` in front, no spaces or dashes: `^(\+?[0-9]{7,15})?$`. Remove spaces and dashes before sending.
- Photos: request one only when `hasPhoto` is true, with the token, as a blob from `.../photo?v={photoUpdatedAt}` (URL-encoded). Upload `multipart/form-data` with one part named `file` (JPEG, PNG or WebP, at most 2 MB) and let the browser set `Content-Type`. Own photo through `/employees/me/photo`; photos of others only for Admins and managers of that department.
- Status changes only through activate/deactivate, never through update.
- `GET /users/employee/{employeeId}` returns the login account; 404 means there is none yet.

### Users

- Users come from Keycloak. There is no "create user" API: use `POST /keycloak/sync-users` and show the returned counts and lists.
- Edit with `PATCH /users/update/{id}`: `roleIds` and `enabled`. `roleIds` replaces the whole list and needs at least one role; ids and names come from `GET /users/roles`.
- Changes reach Keycloak immediately. Someone already logged in keeps the old roles until their token refreshes.

### Projects

- `projectName` (required, at most 150, unique), `description` (at most 1000), `startDate`, `endDate` (not before the start).
- A new project always starts as `DRAFT`. Change the status with `PATCH /projects/update/status/{id}?status=PLANNED`: a query parameter, no body.
- Offer only the values from `GET /projects/{id}/available-statuses`; an empty list means the status is final.

| From | To |
|---|---|
| `DRAFT` | `PLANNED`, `CANCELLED` |
| `PLANNED` | `IN_PROGRESS`, `CANCELLED` |
| `IN_PROGRESS` | `ON_HOLD`, `COMPLETED`, `CANCELLED` |
| `ON_HOLD` | `IN_PROGRESS`, `CANCELLED` |
| `COMPLETED` | `CLOSED` |
| `CANCELLED`, `CLOSED` | None |

`status` (workflow) and `active` (hidden or not) are two different things. Show both.

### Project departments

- Assign with `projectId` and `departmentId`; both must be active, and each pair can exist once (409).
- Can only be changed while it has no KRAs. To move a KRA, edit the KRA.

### KRAs

- Create: `projectDepartmentId`, `kraName` (at most 150, unique within the project department), `description` (at most 500).
- Edit: `kraName`, `description`, `projectId`, `departmentId`. KPAs, assignments and tasks move with the KRA. For Admins, a department that isn't in the project yet is added automatically; managers get 400 or 403.
- KRAs have **no** target, current value, progress or due date. Calculate progress from tasks (below). For a due date, show the project's `endDate` or nothing.

### KPAs

- Create: `projectKraId` (active KRA), `kpaName` (at most 150, unique within the KRA), `description` (at most 500). Edit: name and description only; a KPA can't move to another KRA.
- A KPA has no employee field, because several people can be assigned. Join `GET /project-kpa-employees` by `projectKpaId`.

### KPA assignments

- Assign with `POST /project-kpa-employees/assign` (`projectKpaId`, `employeeId`). Only active employees of the KPA's department: fill the picker with `GET /employees?departmentId={id}&activeOnly=true`.
- Assigning someone who was unassigned before restores the old assignment with its tasks. Assigning someone already active returns 409.
- `{id}` in the paths is the **assignment** id, not the employee or KPA id.
- `PATCH .../update/{id}` moves an assignment to another employee or KPA, only while it has no tasks (409 otherwise).

### Tasks

- Create: `kpaEmployeeAssignmentId`, `taskName` (at most 200, unique within the assignment), `description` (at most 1000). A new task is always `PENDING`.
- Statuses: `PENDING`, `IN_PROGRESS`, `COMPLETED`, in any order.
- Employees may send only `status`. Changing the name or description returns 403.
- Inactive tasks can't be edited: activate them first. The same goes when the KPA or assignment is inactive.
- If an inactive task with the same name exists, creating it again restores it as `PENDING` for Admins and managers, and returns 409 with an explanation for employees.
- A task only has `kpaEmployeeAssignmentId`. Match it to the assignment `id` for the employee, KPA and KRA names.

### Progress

- **Target** = active tasks, **current** = active tasks with status `COMPLETED`, **progress** = current / target x 100.
- One employee on one KPA: use `completionPercentage` from the assignment; the backend calculates it the same way.
- KRA and KPA totals: load all active assignments and tasks, and group by `projectKraId` or `projectKpaId`.
- No tasks: show "Not started", never "At risk", and leave it out of averages.
- Employees receive only their own tasks, so label it "My progress".
- Reload tasks **and** assignments after every task create, status change, deactivate, activate or delete.

### Keycloak and login information

- `GET /keycloak/verify-users`: report of differences between Keycloak and the application. `GET /keycloak/users`: all accounts.
- `GET /security/me` returns `keycloakId`, `firstName`, `lastName`, `email` from the token. `GET /security/authorities` returns the roles as `[{ "authority": "ROLE_..." }]`.

## 8. API reference

All 99 APIs, generated from the backend. Tick each one when the UI uses it, or give a reason in the report.

- **New** = not used by the live frontend build.
- Roles: Manager always means their **own department**; "All" means every role, and lists return only what the role may see.
- `*` = required. Types are listed below the tables.
- Where `PUT` and `PATCH` both exist, use `PATCH`.

### Departments

| Done | API | Who | Send | Returns |
|---|---|---|---|---|
| [ ] | `GET /departments` | All | Query: `activeOnly` | 200 `Wrapped<DepartmentResponseDto[]>` |
| [ ] | `GET /departments/{departmentId}` **New** | All | - | 200 `Wrapped<DepartmentResponseDto>` |
| [ ] | `POST /departments/create` | Admins | `CreateDepartmentRequestDto` | 201 `Wrapped<DepartmentResponseDto>` |
| [ ] | `PATCH /departments/update/{departmentId}` **New** | Admins, Manager | `PatchDepartmentRequestDto` | 200 `Wrapped<DepartmentResponseDto>` |
| [ ] | `PATCH /departments/activate/{departmentId}` | Admins | - | 200 `Wrapped<DepartmentResponseDto>` |
| [ ] | `PATCH /departments/deactivate/{departmentId}` | Admins | - | 200 `Wrapped<DepartmentResponseDto>` |
| [ ] | `PUT /departments/update/{departmentId}` (use `PATCH`) | Admins, Manager | `UpdateDepartmentRequestDto` | 200 `Wrapped<DepartmentResponseDto>` |
| [ ] | `DELETE /departments/delete/{id}` **New** | Admins | - | 204 |

### Designations

| Done | API | Who | Send | Returns |
|---|---|---|---|---|
| [ ] | `GET /designations` | All | Query: `activeOnly`, paging | 200 `Wrapped<Page<DesignationResponseDto>>` |
| [ ] | `GET /designations/{designationId}` **New** | All | - | 200 `Wrapped<DesignationResponseDto>` |
| [ ] | `POST /designations/create` | Admins | `CreateDesignationRequestDto` | 201 `Wrapped<DesignationResponseDto>` |
| [ ] | `PATCH /designations/update/{designationId}` **New** | Admins | `PatchDesignationRequestDto` | 200 `Wrapped<DesignationResponseDto>` |
| [ ] | `PATCH /designations/activate/{designationId}` | Admins | - | 200 `Wrapped<DesignationResponseDto>` |
| [ ] | `PATCH /designations/deactivate/{designationId}` | Admins | - | 200 `Wrapped<DesignationResponseDto>` |
| [ ] | `PUT /designations/update/{designationId}` (use `PATCH`) | Admins | `UpdateDesignationRequestDto` | 200 `Wrapped<DesignationResponseDto>` |
| [ ] | `DELETE /designations/delete/{id}` **New** | Admins | - | 204 |

### Department-designation links

| Done | API | Who | Send | Returns |
|---|---|---|---|---|
| [ ] | `GET /department-designations` | All | Query: `departmentId`, `designationId`, `activeOnly`, paging | 200 `Wrapped<Page<DepartmentDesignationResponseDto>>` |
| [ ] | `GET /department-designations/{id}` **New** | All | - | 200 `Wrapped<DepartmentDesignationResponseDto>` |
| [ ] | `POST /department-designations/create` | Admins | `CreateDepartmentDesignationRequestDto` | 201 `Wrapped<DepartmentDesignationResponseDto>` |
| [ ] | `PATCH /department-designations/update/{id}` **New** | Admins, Manager | `UpdateDepartmentDesignationRequestDto` | 200 `Wrapped<DepartmentDesignationResponseDto>` |
| [ ] | `PATCH /department-designations/activate/{id}` | Admins | - | 200 `Wrapped<DepartmentDesignationResponseDto>` |
| [ ] | `PATCH /department-designations/deactivate/{id}` | Admins | - | 200 `Wrapped<DepartmentDesignationResponseDto>` |
| [ ] | `DELETE /department-designations/delete/{id}` **New** | Admins | - | 204 |

### Employees

| Done | API | Who | Send | Returns |
|---|---|---|---|---|
| [ ] | `GET /employees` | All | Query: `employeeCode`, `departmentId`, `designationId`, `search`, `activeOnly`, paging | 200 `Wrapped<Page<EmployeeResponseDto>>` |
| [ ] | `GET /employees/me` **New** | All | - | 200 `Wrapped<EmployeeResponseDto>` |
| [ ] | `GET /employees/{employeeId}` **New** | All | - | 200 `Wrapped<EmployeeResponseDto>` |
| [ ] | `POST /employees/create` | Admins | `CreateEmployeeRequestDto` | 201 `Wrapped<EmployeeResponseDto>` |
| [ ] | `PATCH /employees/me` **New** | All | `UpdateOwnProfileRequestDto` | 200 `Wrapped<EmployeeResponseDto>` |
| [ ] | `PATCH /employees/me/phone` **New** | All | `UpdatePhoneRequestDto` | 200 `Wrapped<EmployeeResponseDto>` |
| [ ] | `PATCH /employees/update/{employeeId}` **New** | Admins, Manager | `PatchEmployeeRequestDto` | 200 `Wrapped<EmployeeResponseDto>` |
| [ ] | `GET /employees/{employeeId}/photo` **New** | All (same rule as the employee) | - | 200 image bytes |
| [ ] | `PUT /employees/{employeeId}/photo` **New** | Admins, Manager | `FormData` with `file` | 200 `Wrapped<EmployeeResponseDto>` |
| [ ] | `DELETE /employees/{employeeId}/photo` **New** | Admins, Manager | - | 204 |
| [ ] | `PUT /employees/me/photo` **New** | All | `FormData` with `file` | 200 `Wrapped<EmployeeResponseDto>` |
| [ ] | `DELETE /employees/me/photo` **New** | All | - | 204 |
| [ ] | `PATCH /employees/activate/{employeeId}` | Admins | - | 200 `Wrapped<EmployeeResponseDto>` |
| [ ] | `PATCH /employees/deactivate/{employeeId}` | Admins | - | 200 `Wrapped<EmployeeResponseDto>` |
| [ ] | `PUT /employees/update/{employeeId}` (use `PATCH`) | Admins, Manager | `UpdateEmployeeRequestDto` | 200 `Wrapped<EmployeeResponseDto>` |
| [ ] | `DELETE /employees/delete/{id}` **New** | Admins | - | 204 |

### Users

| Done | API | Who | Send | Returns |
|---|---|---|---|---|
| [ ] | `GET /users` | Admins | Query: `activeOnly` | 200 `UserResponseDto[]` |
| [ ] | `GET /users/roles` **New** | Admins | - | 200 `UserRoleResponseDto[]` |
| [ ] | `GET /users/{userId}` **New** | Admins | - | 200 `UserResponseDto` |
| [ ] | `GET /users/employee/{employeeId}` | Admins | - | 200 `UserResponseDto` |
| [ ] | `PATCH /users/update/{userId}` **New** | Admins | `PatchUserRequestDto` | 200 `UserResponseDto` |
| [ ] | `PATCH /users/activate/{userId}` | Admins | - | 200 `UserResponseDto` |
| [ ] | `PATCH /users/deactivate/{userId}` | Admins | - | 200 `UserResponseDto` |
| [ ] | `PUT /users/update/{userId}` (use `PATCH`) | Admins | `UpdateUserRequestDto` | 200 `UserResponseDto` |
| [ ] | `DELETE /users/delete/{id}` **New** | Admins | - | 204 |

### Projects

| Done | API | Who | Send | Returns |
|---|---|---|---|---|
| [ ] | `GET /projects` | All | Query: `status`, `search`, `activeOnly`, paging | 200 `Page<ProjectResponse>` |
| [ ] | `GET /projects/{projectId}` **New** | All | - | 200 `ProjectResponse` |
| [ ] | `GET /projects/{projectId}/available-statuses` | All | - | 200 `ProjectStatus[]` |
| [ ] | `POST /projects/create` | Admins | `ProjectCreateRequest` | 201 `ProjectResponse` |
| [ ] | `PATCH /projects/update/{projectId}` | Admins | `ProjectUpdateRequest` | 200 `ProjectResponse` |
| [ ] | `PATCH /projects/activate/{projectId}` | Admins | - | 204 |
| [ ] | `PATCH /projects/deactivate/{projectId}` | Admins | - | 204 |
| [ ] | `PATCH /projects/update/status/{projectId}` | Admins | Query: `status*` | 200 `ProjectResponse` |
| [ ] | `DELETE /projects/delete/{id}` **New** | Admins | - | 204 |

### Project departments

| Done | API | Who | Send | Returns |
|---|---|---|---|---|
| [ ] | `GET /project-departments` | All | Query: `projectId`, `departmentId`, `projectStatus`, `activeOnly`, paging | 200 `Page<ProjectDepartmentResponse>` |
| [ ] | `GET /project-departments/{id}` **New** | All | - | 200 `ProjectDepartmentResponse` |
| [ ] | `POST /project-departments/assign` | Admins | `ProjectDepartmentCreateRequest` | 201 `ProjectDepartmentResponse` |
| [ ] | `PATCH /project-departments/update/{id}` **New** | Admins | `ProjectDepartmentUpdateRequest` | 200 `ProjectDepartmentResponse` |
| [ ] | `PATCH /project-departments/activate/{id}` | Admins | - | 204 |
| [ ] | `PATCH /project-departments/deactivate/{id}` | Admins | - | 204 |
| [ ] | `DELETE /project-departments/delete/{id}` **New** | Admins | - | 204 |

### KRAs

| Done | API | Who | Send | Returns |
|---|---|---|---|---|
| [ ] | `GET /project-kras` | All | Query: `projectDepartmentId`, `projectId`, `departmentId`, `employeeId`, `search`, `activeOnly`, paging | 200 `Page<ProjectKraResponse>` |
| [ ] | `GET /project-kras/{kraId}` **New** | All | - | 200 `ProjectKraResponse` |
| [ ] | `POST /project-kras/create` | Admins, Manager | `ProjectKraCreateRequest` | 201 `ProjectKraResponse` |
| [ ] | `PATCH /project-kras/update/{kraId}` | Admins, Manager | `ProjectKraUpdateRequest` | 200 `ProjectKraResponse` |
| [ ] | `PATCH /project-kras/activate/{kraId}` | Admins, Manager | - | 204 |
| [ ] | `PATCH /project-kras/deactivate/{kraId}` | Admins, Manager | - | 204 |
| [ ] | `DELETE /project-kras/delete/{id}` **New** | Admins | - | 204 |

### KPAs

| Done | API | Who | Send | Returns |
|---|---|---|---|---|
| [ ] | `GET /project-kpas` | All | Query: `projectKraId`, `projectId`, `departmentId`, `employeeId`, `search`, `activeOnly`, paging | 200 `Page<ProjectKpaResponse>` |
| [ ] | `GET /project-kpas/{projectKpaId}` **New** | All | - | 200 `ProjectKpaResponse` |
| [ ] | `POST /project-kpas/create` | Admins, Manager | `ProjectKpaCreateRequest` | 201 `ProjectKpaResponse` |
| [ ] | `PATCH /project-kpas/update/{projectKpaId}` | Admins, Manager | `ProjectKpaUpdateRequest` | 200 `ProjectKpaResponse` |
| [ ] | `PATCH /project-kpas/activate/{projectKpaId}` | Admins, Manager | - | 204 |
| [ ] | `PATCH /project-kpas/deactivate/{projectKpaId}` | Admins, Manager | - | 204 |
| [ ] | `DELETE /project-kpas/delete/{id}` **New** | Admins | - | 204 |

### KPA assignments

| Done | API | Who | Send | Returns |
|---|---|---|---|---|
| [ ] | `GET /project-kpa-employees` | All | Query: `projectKpaId`, `employeeId`, `projectId`, `departmentId`, `activeOnly`, paging | 200 `Page<ProjectKpaEmployeeResponse>` |
| [ ] | `GET /project-kpa-employees/{id}` **New** | All | - | 200 `ProjectKpaEmployeeResponse` |
| [ ] | `POST /project-kpa-employees/assign` | Admins, Manager | `ProjectKpaEmployeeCreateRequest` | 201 `ProjectKpaEmployeeResponse` |
| [ ] | `PATCH /project-kpa-employees/update/{id}` **New** | Admins, Manager | `ProjectKpaEmployeeUpdateRequest` | 200 `ProjectKpaEmployeeResponse` |
| [ ] | `PATCH /project-kpa-employees/activate/{id}` | Admins, Manager | - | 204 |
| [ ] | `PATCH /project-kpa-employees/deactivate/{id}` | Admins, Manager | - | 204 |
| [ ] | `DELETE /project-kpa-employees/delete/{id}` **New** | Admins | - | 204 |

### Tasks

| Done | API | Who | Send | Returns |
|---|---|---|---|---|
| [ ] | `GET /project-kpa-tasks` | All | Query: `assignmentId`, `employeeId`, `projectId`, `departmentId`, `status`, `search`, `activeOnly`, paging | 200 `Page<ProjectKpaTaskResponse>` |
| [ ] | `GET /project-kpa-tasks/{taskId}` **New** | All | - | 200 `ProjectKpaTaskResponse` |
| [ ] | `POST /project-kpa-tasks/create` | All | `ProjectKpaTaskCreateRequest` | 201 `ProjectKpaTaskResponse` |
| [ ] | `PATCH /project-kpa-tasks/update/{taskId}` | All | `ProjectKpaTaskUpdateRequest` | 200 `ProjectKpaTaskResponse` |
| [ ] | `PATCH /project-kpa-tasks/activate/{taskId}` | Admins, Manager | - | 204 |
| [ ] | `PATCH /project-kpa-tasks/deactivate/{taskId}` | Admins, Manager | - | 204 |
| [ ] | `DELETE /project-kpa-tasks/delete/{id}` **New** | Admins | - | 204 |

### Keycloak

| Done | API | Who | Send | Returns |
|---|---|---|---|---|
| [ ] | `GET /keycloak/users` | Admins | - | 200 `KeycloakUserResponse[]` |
| [ ] | `GET /keycloak/verify-users` | Admins | - | 200 `KeycloakUserVerificationResult` |
| [ ] | `POST /keycloak/sync-users` | Admins | - | 200 `KeycloakUserSyncResult` |

### Status lists

| Done | API | Who | Send | Returns |
|---|---|---|---|---|
| [ ] | `GET /enums/task-statuses` | Any login | - | 200 `TaskStatus[]` |
| [ ] | `GET /enums/project-statuses` **New** | Any login | - | 200 `ProjectStatus[]` |

### Logged-in user

| Done | API | Who | Send | Returns |
|---|---|---|---|---|
| [ ] | `GET /security/me` | Any login | - | 200 `unknown` |
| [ ] | `GET /security/authorities` | Any login | - | 200 `unknown` |

### Types

```ts
type ProjectStatus = "DRAFT" | "PLANNED" | "IN_PROGRESS" | "ON_HOLD" | "COMPLETED" | "CANCELLED" | "CLOSED";
type TaskStatus = "PENDING" | "IN_PROGRESS" | "COMPLETED";

interface Wrapped<T> { success: boolean; status: number; message: string; data: T; timestamp: string; }
interface Page<T> { content: T[]; totalElements: number; totalPages: number; number: number; size: number; numberOfElements: number; first: boolean; last: boolean; empty: boolean; }

// Requests: a field with "?" is optional. Dates are "YYYY-MM-DD".
interface CreateDepartmentDesignationRequestDto {
  departmentId: number;
  designationId: number;
}

interface CreateDepartmentRequestDto {
  departmentName: string; // max 150
  description?: string; // max 500
}

interface CreateDesignationRequestDto {
  designationName: string; // max 150
  description?: string; // max 500
  departmentIds?: number[];
}

interface CreateEmployeeRequestDto {
  employeeCode: number;
  firstName: string; // max 100
  lastName?: string; // max 100
  email: string; // max 150
  phone?: string; // see the phone rule
  joiningDate?: string; // date
  departmentDesignationIds: number[];
}

interface PatchDepartmentRequestDto {
  departmentName?: string; // max 150
  description?: string; // max 500
}

interface PatchDesignationRequestDto {
  designationName?: string; // max 150
  description?: string; // max 500
}

interface PatchEmployeeRequestDto {
  firstName?: string; // max 100
  lastName?: string; // max 100
  phone?: string; // see the phone rule
  joiningDate?: string; // date
  departmentDesignationIds?: number[];
}

interface PatchUserRequestDto {
  roleIds?: number[];
  enabled?: boolean;
}

interface ProjectCreateRequest {
  projectName: string; // max 150
  description?: string; // max 1000
  startDate?: string; // date
  endDate?: string; // date
}

interface ProjectDepartmentCreateRequest {
  projectId: number;
  departmentId: number;
}

interface ProjectDepartmentUpdateRequest {
  projectId?: number;
  departmentId?: number;
}

interface ProjectKpaCreateRequest {
  projectKraId: number;
  kpaName: string; // max 150
  description?: string; // max 500
}

interface ProjectKpaEmployeeCreateRequest {
  projectKpaId: number;
  employeeId: number;
}

interface ProjectKpaEmployeeUpdateRequest {
  projectKpaId?: number;
  employeeId?: number;
}

interface ProjectKpaTaskCreateRequest {
  kpaEmployeeAssignmentId: number;
  taskName: string; // max 200
  description?: string; // max 1000
}

interface ProjectKpaTaskUpdateRequest {
  taskName?: string; // max 200
  description?: string; // max 1000
  status?: TaskStatus;
}

interface ProjectKpaUpdateRequest {
  kpaName?: string; // max 150
  description?: string; // max 500
}

interface ProjectKraCreateRequest {
  projectDepartmentId: number;
  kraName: string; // max 150
  description?: string; // max 500
}

interface ProjectKraUpdateRequest {
  kraName?: string; // max 150
  description?: string; // max 500
  projectId?: number;
  departmentId?: number;
}

interface ProjectUpdateRequest {
  projectName?: string; // max 150
  description?: string; // max 1000
  startDate?: string; // date
  endDate?: string; // date
}

interface UpdateDepartmentDesignationRequestDto {
  departmentId?: number;
  designationId?: number;
}

interface UpdateDepartmentRequestDto {
  departmentName: string; // max 150
  description?: string; // max 500
}

interface UpdateDesignationRequestDto {
  designationName: string; // max 150
  description?: string; // max 500
}

interface UpdateEmployeeRequestDto {
  firstName: string; // max 100
  lastName: string; // max 100
  phone?: string; // see the phone rule
  joiningDate?: string; // date
  departmentDesignationIds: number[];
}

interface UpdateOwnProfileRequestDto {
  firstName?: string; // max 100
  lastName?: string; // max 100
  phone?: string; // see the phone rule
}

interface UpdatePhoneRequestDto {
  phone: string; // see the phone rule
}

interface UpdateUserRequestDto {
  roleIds: number[];
  enabled: boolean;
}

// Responses: optional values such as phone, description, lastName and dates can be null.
interface DepartmentDesignationResponseDto {
  id: number;
  departmentId: number;
  departmentName: string;
  designationId: number;
  designationName: string;
  active: boolean;
}

interface DepartmentResponseDto {
  id: number;
  departmentCode: number;
  departmentName: string;
  description: string;
  active: boolean;
}

interface DesignationResponseDto {
  id: number;
  designationName: string;
  description: string;
  active: boolean;
  departmentIds: number[];
  departmentDesignationIds: number[];
}

interface EmployeeDepartmentResponseDto {
  id: number;
  departmentCode: number;
  departmentName: string;
}

interface EmployeeDesignationResponseDto {
  id: number;
  designationName: string;
}

interface EmployeeResponseDto {
  id: number;
  employeeCode: number;
  firstName: string;
  lastName: string;
  email: string;
  phone: string; // see the phone rule
  joiningDate: string; // date
  department: EmployeeDepartmentResponseDto;
  designations: EmployeeDesignationResponseDto[];
  active: boolean;
  hasPhoto: boolean;
  photoUpdatedAt: string | null; // date-time; null without a photo
}

interface KeycloakUserResponse {
  id: string;
  username: string;
  firstName: string;
  lastName: string;
  email: string;
  enabled: boolean;
  emailVerified: boolean;
  roles: string[];
}

interface KeycloakUserSyncResult {
  total: number;
  created: number;
  updated: number;
  skipped: number;
  failed: number;
  rolesAdded: number;
  createdUsers: string[];
  updatedUsers: string[];
  skippedUsers: string[];
  failedUsers: string[];
  roleChanges: string[];
  rolesOnlyInPms: string[];
  unknownRoles: string[];
}

interface KeycloakUserVerificationResult {
  pmsUsersChecked: number;
  matched: number;
  missingInKeycloak: number;
  emailMismatches: number;
  employeeLinkErrors: number;
  keycloakAccountsWithoutPmsUser: number;
  missingUsers: string[];
  emailMismatchUsers: string[];
  employeeLinkErrorsDetails: string[];
  keycloakIdMismatchUsers: string[];
  keycloakAccountsWithoutPmsUserDetails: string[];
}

interface ProjectDepartmentResponse {
  id: number;
  projectId: number;
  projectName: string;
  startDate: string; // date
  endDate: string; // date
  projectStatus: ProjectStatus;
  departmentId: number;
  departmentName: string;
  active: boolean;
}

interface ProjectKpaEmployeeResponse {
  id: number;
  projectKpaId: number;
  employeeId: number;
  completionPercentage: number;
  active: boolean;
  employeeCode: number;
  employeeName: string;
  projectKpaName: string;
  projectKraId: number;
  projectKraName: string;
  projectId: number;
  projectName: string;
  departmentId: number;
  departmentName: string;
}

interface ProjectKpaResponse {
  id: number;
  projectKraId: number;
  projectKraName: string;
  kpaName: string;
  description: string;
  active: boolean;
  projectId: number;
  projectName: string;
  departmentId: number;
  departmentName: string;
}

interface ProjectKpaTaskResponse {
  id: number;
  kpaEmployeeAssignmentId: number;
  taskName: string;
  description: string;
  status: TaskStatus;
  active: boolean;
}

interface ProjectKraResponse {
  id: number;
  projectDepartmentId: number;
  projectId: number;
  projectName: string;
  departmentId: number;
  departmentName: string;
  kraName: string;
  description: string;
  active: boolean;
}

interface ProjectResponse {
  id: number;
  projectName: string;
  description: string;
  startDate: string; // date
  endDate: string; // date
  status: ProjectStatus;
  active: boolean;
}

interface UserResponseDto {
  id: number;
  employeeId: number;
  employeeCode: number;
  keycloakId: string;
  firstName: string;
  lastName: string;
  email: string;
  enabled: boolean;
  roles: UserRoleResponseDto[];
}

interface UserRoleResponseDto {
  id: number;
  name: string;
}
```

## 9. Final check

Test on **dev**, with test records, once per role.

**Employee**
- [ ] Can edit own first name, last name and phone, and the header shows the new name at once
- [ ] An invalid phone shows the error next to the field; an empty phone clears it
- [ ] Sees no edit, deactivate or delete buttons anywhere else
- [ ] Sees all KRAs of their department, but only their own KPAs and tasks
- [ ] Can create a task and change its status, but can't rename it

**Manager**
- [ ] Can edit their own department and its employees; other departments have no edit button
- [ ] Can't change their own designation or joining date
- [ ] Can create and edit KRAs, KPAs, assignments and tasks of their department; the KRA's department is read-only
- [ ] Sees no permanent delete and no Users page

**HR admin and admin (both)**
- [ ] Can open Users, change roles, sync, verify, activate and deactivate
- [ ] Editing an employee with two designations keeps both
- [ ] Deactivate says "deactivated", and the record can be activated again
- [ ] Delete asks for confirmation, and removes the record
- [ ] Deleting a department that has employees shows the backend's 409 message
- [ ] A KPA with an assigned employee can't be deleted; after unassigning, a KPA without tasks can
- [ ] A KPA with tasks shows the 409 message and offers Deactivate
- [ ] Can't deactivate or delete their own account

**Everywhere**
- [ ] All lists, dropdowns and counts work with more than 20 records
- [ ] Every 204 response is handled without a JSON error
- [ ] Every error shows the backend's `message`
- [ ] Completing a task updates task, assignment, KPA, KRA and dashboard progress without a page reload
- [ ] No page shows a field the backend doesn't have
- [ ] No API data in `console.log`, no hard-coded API URLs
- [ ] Lint, tests and the production build pass
- [ ] Every API in section 8 is ticked or has a reason in the report
