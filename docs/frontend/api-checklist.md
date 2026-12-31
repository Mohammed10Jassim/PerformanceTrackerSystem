# API checklist

All 99 backend APIs. Tick each one once the UI uses it, or note why it isn't needed.

- Request and response fields: Swagger (see the [integration guide](./README.md#swagger)).
- "Admins" means `ADMIN` and `HR_ADMIN`. "Manager" always means their **own department** only. "All" lists return only what the role may see.
- Where both `PUT` and `PATCH` `/update/...` exist, use **`PATCH`**. `PUT` stays for the current screens and needs every required field.

## Departments

| Done | API | Who |
|---|---|---|
| [ ] | `GET /departments` | All |
| [ ] | `GET /departments/{departmentId}` | All |
| [ ] | `POST /departments/create` | Admins |
| [ ] | `PUT /departments/update/{departmentId}` | Admins, Manager |
| [ ] | `PATCH /departments/activate/{departmentId}` | Admins |
| [ ] | `PATCH /departments/deactivate/{departmentId}` | Admins |
| [ ] | `PATCH /departments/update/{departmentId}` | Admins, Manager |
| [ ] | `DELETE /departments/delete/{id}` | Admins |

## Designations

| Done | API | Who |
|---|---|---|
| [ ] | `GET /designations` | All |
| [ ] | `GET /designations/{designationId}` | All |
| [ ] | `POST /designations/create` | Admins |
| [ ] | `PUT /designations/update/{designationId}` | Admins |
| [ ] | `PATCH /designations/activate/{designationId}` | Admins |
| [ ] | `PATCH /designations/deactivate/{designationId}` | Admins |
| [ ] | `PATCH /designations/update/{designationId}` | Admins |
| [ ] | `DELETE /designations/delete/{id}` | Admins |

## Department designations

| Done | API | Who |
|---|---|---|
| [ ] | `GET /department-designations` | All |
| [ ] | `GET /department-designations/{id}` | All |
| [ ] | `POST /department-designations/create` | Admins |
| [ ] | `PATCH /department-designations/activate/{id}` | Admins |
| [ ] | `PATCH /department-designations/deactivate/{id}` | Admins |
| [ ] | `PATCH /department-designations/update/{id}` | Admins, Manager |
| [ ] | `DELETE /department-designations/delete/{id}` | Admins |

## Employees

| Done | API | Who |
|---|---|---|
| [ ] | `GET /employees` | All |
| [ ] | `GET /employees/me` | All |
| [ ] | `GET /employees/{employeeId}` | All |
| [ ] | `POST /employees/create` | Admins |
| [ ] | `PUT /employees/update/{employeeId}` | Admins, Manager |
| [ ] | `PATCH /employees/activate/{employeeId}` | Admins |
| [ ] | `PATCH /employees/deactivate/{employeeId}` | Admins |
| [ ] | `PATCH /employees/me` | All |
| [ ] | `PATCH /employees/me/phone` | All |
| [ ] | `PATCH /employees/update/{employeeId}` | Admins, Manager |
| [ ] | `GET /employees/{employeeId}/photo` | All |
| [ ] | `PUT /employees/{employeeId}/photo` | Admins, Manager |
| [ ] | `DELETE /employees/{employeeId}/photo` | Admins, Manager |
| [ ] | `PUT /employees/me/photo` | All |
| [ ] | `DELETE /employees/me/photo` | All |
| [ ] | `DELETE /employees/delete/{id}` | Admins |

## Users

| Done | API | Who |
|---|---|---|
| [ ] | `GET /users` | Admins |
| [ ] | `GET /users/employee/{employeeId}` | Admins |
| [ ] | `GET /users/roles` | Admins |
| [ ] | `GET /users/{userId}` | Admins |
| [ ] | `PUT /users/update/{userId}` | Admins |
| [ ] | `PATCH /users/activate/{userId}` | Admins |
| [ ] | `PATCH /users/deactivate/{userId}` | Admins |
| [ ] | `PATCH /users/update/{userId}` | Admins |
| [ ] | `DELETE /users/delete/{id}` | Admins |

## Projects

| Done | API | Who |
|---|---|---|
| [ ] | `GET /projects` | All |
| [ ] | `GET /projects/{projectId}` | All |
| [ ] | `GET /projects/{projectId}/available-statuses` | All |
| [ ] | `POST /projects/create` | Admins |
| [ ] | `PATCH /projects/activate/{projectId}` | Admins |
| [ ] | `PATCH /projects/deactivate/{projectId}` | Admins |
| [ ] | `PATCH /projects/update/status/{projectId}` | Admins |
| [ ] | `PATCH /projects/update/{projectId}` | Admins |
| [ ] | `DELETE /projects/delete/{id}` | Admins |

## Project departments

| Done | API | Who |
|---|---|---|
| [ ] | `GET /project-departments` | All |
| [ ] | `GET /project-departments/{id}` | All |
| [ ] | `POST /project-departments/assign` | Admins |
| [ ] | `PATCH /project-departments/activate/{id}` | Admins |
| [ ] | `PATCH /project-departments/deactivate/{id}` | Admins |
| [ ] | `PATCH /project-departments/update/{id}` | Admins |
| [ ] | `DELETE /project-departments/delete/{id}` | Admins |

## KRAs

| Done | API | Who |
|---|---|---|
| [ ] | `GET /project-kras` | All |
| [ ] | `GET /project-kras/{kraId}` | All |
| [ ] | `POST /project-kras/create` | Admins, Manager |
| [ ] | `PATCH /project-kras/activate/{kraId}` | Admins, Manager |
| [ ] | `PATCH /project-kras/deactivate/{kraId}` | Admins, Manager |
| [ ] | `PATCH /project-kras/update/{kraId}` | Admins, Manager |
| [ ] | `DELETE /project-kras/delete/{id}` | Admins |

## KPAs

| Done | API | Who |
|---|---|---|
| [ ] | `GET /project-kpas` | All |
| [ ] | `GET /project-kpas/{projectKpaId}` | All |
| [ ] | `POST /project-kpas/create` | Admins, Manager |
| [ ] | `PATCH /project-kpas/activate/{projectKpaId}` | Admins, Manager |
| [ ] | `PATCH /project-kpas/deactivate/{projectKpaId}` | Admins, Manager |
| [ ] | `PATCH /project-kpas/update/{projectKpaId}` | Admins, Manager |
| [ ] | `DELETE /project-kpas/delete/{id}` | Admins |

## KPA assignments

| Done | API | Who |
|---|---|---|
| [ ] | `GET /project-kpa-employees` | All |
| [ ] | `GET /project-kpa-employees/{id}` | All |
| [ ] | `POST /project-kpa-employees/assign` | Admins, Manager |
| [ ] | `PATCH /project-kpa-employees/activate/{id}` | Admins, Manager |
| [ ] | `PATCH /project-kpa-employees/deactivate/{id}` | Admins, Manager |
| [ ] | `PATCH /project-kpa-employees/update/{id}` | Admins, Manager |
| [ ] | `DELETE /project-kpa-employees/delete/{id}` | Admins |

## Tasks

| Done | API | Who |
|---|---|---|
| [ ] | `GET /project-kpa-tasks` | All |
| [ ] | `GET /project-kpa-tasks/{taskId}` | All |
| [ ] | `POST /project-kpa-tasks/create` | All |
| [ ] | `PATCH /project-kpa-tasks/activate/{taskId}` | Admins, Manager |
| [ ] | `PATCH /project-kpa-tasks/deactivate/{taskId}` | Admins, Manager |
| [ ] | `PATCH /project-kpa-tasks/update/{taskId}` | All |
| [ ] | `DELETE /project-kpa-tasks/delete/{id}` | Admins |

## Keycloak

| Done | API | Who |
|---|---|---|
| [ ] | `GET /keycloak/users` | Admins |
| [ ] | `GET /keycloak/verify-users` | Admins |
| [ ] | `POST /keycloak/sync-users` | Admins |

## Status lists

| Done | API | Who |
|---|---|---|
| [ ] | `GET /enums/project-statuses` | Any login |
| [ ] | `GET /enums/task-statuses` | Any login |

## Logged-in user

| Done | API | Who |
|---|---|---|
| [ ] | `GET /security/authorities` | Any login |
| [ ] | `GET /security/me` | Any login |
