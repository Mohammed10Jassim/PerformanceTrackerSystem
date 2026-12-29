# Employee status (Active / Inactive): note for the frontend

**The disabled Status field in "Edit employee" is correct. Please keep it read-only.**
The update API does not accept a status. If `active` is sent to `PUT /employees/update/{employeeId}`, it is
ignored: the API returns 200 and the status does not change.

What is missing is a separate **Deactivate / Activate** action.

## What to build

- Add a button to the employee list row or the employee dialog: **Deactivate** when `active` is `true`,
  **Activate** when it is `false`.
- Show it only to `ADMIN` and `HR_ADMIN`.
- Ask for confirmation before deactivating, for example:
  > Deactivate {name}? They will no longer be able to log in. Their KPA assignments are kept.
- Hide the button for the logged-in user's own record. The backend does not prevent admins from
  deactivating themselves, and that locks them out.
- Disable the button while the request is running, and reload the employee afterwards.

## API calls

| Action | Request |
|---|---|
| Deactivate | `PATCH /employees/deactivate/{employeeId}` |
| Activate | `PATCH /employees/activate/{employeeId}` |

- Header: `Authorization: Bearer <access token>`
- Body: none
- `employeeId` is the employee's `id`, **not** `employeeCode`

### Success: 200

```json
{
  "success": true,
  "status": 200,
  "message": "Employee deactivated successfully.",
  "data": { "id": 123, "active": false },
  "timestamp": "..."
}
```

`data` is the full employee, as in `GET /employees/{id}`; it is shortened here. Activating returns
`"Employee activated successfully."` and `"active": true`.

### Errors

Show `message` to the user.

| HTTP | `errorCode` | When |
|---|---|---|
| 400 | `EMP-005` | Activate: the employee is already active |
| 400 | `EMP-006` | Deactivate: the employee is already inactive |
| 400 | `GEN-001` | The id is not a number |
| 401 | none | Not logged in, or the token has expired |
| 403 | `AUTH-002` | The user is not `ADMIN` or `HR_ADMIN` |
| 403 | none | The logged-in user's own account has been deactivated |
| 404 | `EMP-001` | The employee does not exist |
| 500 | `GEN-002` | Unexpected error, for example Keycloak is unreachable. The status is not changed |

For `EMP-005` and `EMP-006`, reload the employee, because the screen was out of date.

```json
{
  "timestamp": "...",
  "status": 400,
  "error": "Bad Request",
  "errorCode": "EMP-006",
  "message": "Employee is already inactive.",
  "path": "/employees/deactivate/123",
  "traceId": "..."
}
```

The two responses without an `errorCode` have the shape `{ "success": false, "status": ..., "message": "..." }`.

## What the backend does

| | Deactivate | Activate |
|---|---|---|
| Employee | Inactive | Active |
| Login (application and Keycloak) | Disabled | Enabled again |
| KPA assignments | Kept | Unchanged |

- No extra call to `/users/activate` is needed after activating.
- An inactive employee cannot be given new KPA assignments. Use `GET /employees?activeOnly=true` for pickers.
- An employee without a login can be activated and deactivated in the same way.

## How to test

1. As `ADMIN`, deactivate a test employee and reload the page: the status is Inactive.
2. Log in as that employee: it fails.
3. Activate the employee and reload: the status is Active, and they can log in again.
4. Log in as `MANAGER` or `EMPLOYEE`: the button is not visible.
