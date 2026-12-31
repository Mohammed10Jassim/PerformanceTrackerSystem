# Frontend integration guide

What to fix and integrate in the Performance Tracker UI, based on the backend APIs and the bundle live on 2026-12-28 (`main.190987dc.js`).

**Order of work**

1. [Fix "Assigned to employees" showing 0](#1-fix-assigned-to-employees-showing-0)
2. [Show real progress and target on KRAs](#2-show-real-progress-and-target-on-kras)
3. [Remove calls to APIs that don't exist](#3-remove-calls-to-apis-that-dont-exist)
4. [Integrate the APIs the UI doesn't use yet](#4-integrate-the-apis-the-ui-doesnt-use-yet)
5. [Check every role](#5-check-every-role)

KPA Tasks already works; keep it as it is and only add the missing actions in step 4.

## Basics

| | |
|---|---|
| Production API | `https://api-performance.rishikirti.com` |
| Auth | Keycloak token on every request: `Authorization: Bearer <token>` |
| Roles | `ADMIN`, `HR_ADMIN`, `MANAGER`, `EMPLOYEE` (client `performance-tracker`) |
| Paging | `page` (starts at 0), `size` (default **20**), `sort=field,asc` |

**Two response shapes**

- Wrapped, read `response.data.data`: departments, designations, department-designations, employees.
- Not wrapped, read `response.data`: projects, project-departments, KRAs, KPAs, assignments, tasks, users, enums, keycloak.

Paged lists hold their rows in `content` and the full count in `totalElements`. Always send `size` when filling a dropdown: the KRA dropdown on the KPA page calls `/project-kras` without it, so it stops at 20 rows.

**Errors:** show `message` from the response. Validation errors (400) also have `validationErrors`, a map of field to message.

| Status | Meaning |
|---|---|
| 400 | Invalid input or a business rule |
| 401 | Not logged in, or the token expired |
| 403 | This role may not do or see this |
| 404 | Not found |
| 409 | Duplicate |

## 1. Fix "Assigned to employees" showing 0

**Cause:** the card counts rows from `GET /project-kpas` that have an `employeeName`. That API has no such field, because one KPA can be assigned to many employees.

**Fix:** load the assignments and join them by KPA id.

```
GET /project-kpa-employees?activeOnly=true&page=0&size=1000
```

```json
{
  "id": 15,
  "projectKpaId": 51,
  "projectKpaName": "Build login screen",
  "employeeId": 110,
  "employeeCode": 1024,
  "employeeName": "Asha Rao",
  "projectKraId": 24,
  "projectKraName": "Application Development",
  "projectId": 1,
  "projectName": "RKT Timesheet",
  "departmentId": 15,
  "departmentName": "Software Development",
  "completionPercentage": 50.00,
  "active": true
}
```

```js
const byKpa = {};
assignments.forEach((a) => {
  (byKpa[a.projectKpaId] ||= []).push(a);
});

// Card: how many of the listed KPAs have at least one employee
const assignedKpaCount = kpas.filter((k) => byKpa[k.id]?.length).length;

// Employee column on each KPA row (can be several names)
const namesFor = (kpaId) => (byKpa[kpaId] ?? []).map((a) => a.employeeName);
```

Reload the assignments after `POST /project-kpa-employees/assign` so the card updates.

`GET /project-kpas` also returns `projectId`, `projectName`, `departmentId` and `departmentName` now, so the extra lookups that work out the project name can go.

## 2. Show real progress and target on KRAs

**Cause:** the KRA page and the dashboard read `target`, `current`, `progress` and `dueDate` from `GET /project-kras`. The backend has none of these fields, so everything shows `0 / 0`, 0% and "At risk".

**Fix:** use the tasks that already exist under each KPA. No new API is needed.

- **Target** = tasks created (active tasks)
- **Current** = tasks with status `COMPLETED`
- **Progress** = current / target x 100

```
GET /project-kpa-tasks?activeOnly=true&page=0&size=1000
GET /project-kpa-employees?activeOnly=true&page=0&size=1000
```

A task has only `kpaEmployeeAssignmentId`. The assignment with that `id` gives its KPA and KRA. If `totalElements` is larger than the rows you received, load the next pages too, or the counts will be too low.

```js
const assignmentById = Object.fromEntries(assignments.map((a) => [a.id, a]));

// key is "projectKraId" or "projectKpaId"
function countTasks(key) {
  const totals = {};
  tasks.forEach((task) => {
    const assignment = assignmentById[task.kpaEmployeeAssignmentId];
    if (!assignment) return; // employee was unassigned
    const t = (totals[assignment[key]] ||= { current: 0, target: 0 });
    t.target += 1;
    if (task.status === "COMPLETED") t.current += 1;
  });
  return totals;
}

const byKra = countTasks("projectKraId");
const byKpa = countTasks("projectKpaId");

// null = no tasks yet: show "Not started", not "At risk"
const progress = (t) => (t ? Math.round((t.current / t.target) * 100) : null);
```

Example: a KRA with 8 tasks, 6 of them completed, shows `6 / 8` and 75%.

| UI element | Show |
|---|---|
| KRA "Current / Target" | `byKra[id].current / byKra[id].target` (`0 / 0` if there are no tasks) |
| KRA progress bar | `progress(byKra[id])` |
| KPA progress | `progress(byKpa[id])` |
| One employee's progress on a KPA | `completionPercentage` from the assignment; the backend calculates it the same way |
| Dashboard "KRA progress", average, "at risk" | `progress(byKra[id])`; leave out KRAs with `null` |
| Due | Hide it, or show the project's `endDate` from `GET /projects` |

- Reload tasks and assignments after any task change, so progress moves immediately.
- An employee only receives their **own** tasks. Label the number "My progress" for them; it is not the whole KRA's progress.

## 3. Remove calls to APIs that don't exist

| UI call | Do this instead |
|---|---|
| `POST /users/create` | Users come from Keycloak. Remove the form and use `POST /keycloak/sync-users` |
| `POST /keycloak/import-users` | Remove the import button; use `POST /keycloak/sync-users` |

## 4. Integrate the APIs the UI doesn't use yet

"Admins" means `ADMIN` and `HR_ADMIN`. Hide buttons a role can't use; the backend also blocks them.

### KRAs

| API | Who | Add to the UI |
|---|---|---|
| `PATCH /project-kras/update/{kraId}` | Admins, Manager | Edit KRA form |
| `PATCH /project-kras/activate/{kraId}` | Admins, Manager | "Activate" on inactive KRAs |
| `GET /project-kras?employeeId=` | Admins, Manager | Employee filter |
| `GET /project-kras?projectId=` | All | Project filter |

Body for update, where every field is optional and only sent fields change:

```json
{ "kraName": "...", "description": "...", "projectId": 1, "departmentId": 15 }
```

- **Admins** can change everything. If the department isn't assigned to the project yet, the backend assigns it.
- **Managers** can change the name, description and project. Show the department as read-only (changing it returns 403), and list only projects from `GET /project-departments?departmentId=...&activeOnly=true`.
- KPAs, assigned employees and tasks stay on the KRA when it moves.

### KPAs and assignments

| API | Who | Add to the UI |
|---|---|---|
| `PATCH /project-kpas/update/{id}` | Admins, Manager | Edit KPA (`kpaName`, `description`) |
| `PATCH /project-kpas/activate/{id}` | Admins, Manager | "Activate" on inactive KPAs |
| `GET /project-kpas?projectKraId=&projectId=&departmentId=&employeeId=&search=` | All (`employeeId`: Admins, Manager) | Server-side filters |
| `PATCH /project-kpa-employees/deactivate/{id}` | Admins, Manager | "Unassign" employee |
| `PATCH /project-kpa-employees/activate/{id}` | Admins, Manager | "Re-assign" employee |
| `GET /project-kpa-employees?projectKpaId=&employeeId=&projectId=&departmentId=` | All | "Who is assigned to what" screen with progress |

`{id}` for assignments is the assignment `id`, not the employee or KPA id. Only employees of the KRA's department can be assigned, so fill the employee picker with `GET /employees?departmentId=...&activeOnly=true`.

### Tasks

| API | Who | Add to the UI |
|---|---|---|
| `PATCH /project-kpa-tasks/update/{taskId}` with `taskName`, `description` | Admins, Manager | Edit task. Employees may change only `status` |
| `PATCH /project-kpa-tasks/deactivate/{taskId}` | Admins, Manager | Remove task |
| `PATCH /project-kpa-tasks/activate/{taskId}` | Admins, Manager | Restore task |

Tasks carry `kpaEmployeeAssignmentId`. Match it to the assignment `id` for the employee, KPA and KRA names.

### Projects

| API | Who | Add to the UI |
|---|---|---|
| `GET /projects/{id}/available-statuses` | All | Options for the status dropdown |
| `PATCH /projects/update/status/{id}?status=PLANNED` | Admins | Change status (query parameter, no body) |
| `PATCH /projects/activate/{id}` | Admins | Restore a project |
| `PATCH /project-departments/deactivate/{id}` | Admins | Remove a department from a project |
| `PATCH /project-departments/activate/{id}` | Admins | Restore it |

Only offer the statuses that `available-statuses` returns; other changes are rejected.

### Organisation, users and lookups

| API | Who | Add to the UI |
|---|---|---|
| `PATCH /departments/activate/{id}` | Admins | Restore a department |
| `POST /department-designations/create` | Admins | Link a designation to a department (`departmentId`, `designationId`) |
| `PATCH /department-designations/activate/{id}`, `/deactivate/{id}` | Admins | Manage those links |
| `GET /employees?employeeCode=&departmentId=&designationId=&search=` | All (results depend on role) | Server-side employee filters |
| `PATCH /employees/me/phone` with `{"phone": "+919876543210"}` | Any role, own record only | "Edit mobile number" in the profile. 7 to 15 digits, optional leading `+`, no spaces; `""` clears it |
| `GET /users/employee/{employeeId}` | Admins | Login account on the employee page |
| `GET /keycloak/users` | Admins | Keycloak accounts list |
| `GET /keycloak/verify-users` | Admins | "Check accounts" report |
| `GET /enums/task-statuses`, `GET /enums/project-statuses` | Any login | Status lists, instead of hard-coding them |
| `GET /security/me` | Any login | Name and email in the profile |
| `GET /security/authorities` | Any login | The logged-in user's roles |

`PUT /users/update/{userId}` needs `roleIds`, but no API lists all roles with their ids. Ask the backend for one if the role picker is incomplete.

### Detail endpoints

Use these for detail pages and deep links instead of searching a loaded list: `GET /departments/{id}`, `/designations/{id}`, `/department-designations/{id}`, `/employees/{id}`, `/projects/{id}`, `/project-departments/{id}`, `/project-kras/{id}`, `/project-kpas/{id}`, `/project-kpa-employees/{id}`, `/project-kpa-tasks/{id}`, `/users/{id}`.

## 5. Check every role

| Screen | Employee | Manager           | Admins |
|---|---|-------------------|---|
| KRAs | All in their department, plus any they're assigned to | Their department  | All |
| KPAs | Only their own | Their department  | All |
| Assignments and progress | Only their own | Their department  | All |
| Tasks | Only their own | Their department  | All |
| Create, edit, assign | Can create own tasks and change their status | Their department  | All |

The backend applies these rules. Don't filter by role in the UI; show what the API returns.

**Done when**

- [ ] "Assigned to employees" matches the KPAs that have active assignments
- [ ] Completing a task changes KPA, KRA and dashboard progress without a page reload
- [ ] KRA "Current / Target" shows completed / created tasks
- [ ] KRAs with no tasks show "Not started", not "At risk"
- [ ] A manager can't edit a KRA's department; an admin can
- [ ] An employee sees all department KRAs but only their own KPAs
- [ ] Nothing calls `/users/create` or `/keycloak/import-users`
- [ ] Every API in step 4 is reachable from a screen
