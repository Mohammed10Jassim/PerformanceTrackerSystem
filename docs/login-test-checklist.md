# Login test checklist

Checks that the automated tests cannot do, because they use fake logins and a fake Keycloak. Write the date and result next to each step. Expected results are taken from the code.

| Part | What | Where | Real data at risk? |
|---|---|---|---|
| A | A removed person can no longer log in | Dev first, then **prod** | No, uses a test person only |
| B | Employee, manager and admin rights | **Dev only** | Deletes are permanent |
| C | Photos | Prod, after the new frontend is live | No |

Do part A first. It must also run on prod, because prod has its own Keycloak and its own permissions.

## Preparation

**Logins:** use a normal window for the admin and a private window for the person being tested.

**Calling an API that has no button yet:**

1. Log in to the website, press F12 and open **Network**. Click any API request and copy the `Authorization` value without the word `Bearer`.
2. Open **Console** in the same window, fill in the first two lines and paste:

```js
var API = "https://api-performance.rishikirti.com";   // dev: your dev backend address
var TOKEN = "paste the token here";
var call = (method, path, body) => fetch(API + path, {
  method,
  headers: { Authorization: "Bearer " + TOKEN, ...(body && { "Content-Type": "application/json" }) },
  body: body && JSON.stringify(body),
}).then(async r => console.log(r.status, await r.text()));
```

3. Example: `call("GET", "/employees/me")`

A **401** means the token has expired (15 minutes in the repository's Keycloak settings). Copy a new one. Never share a token.

## Part A: a removed person cannot log in

### A1. Create the test person

- [ ] Website, as admin: create employee `TEST Login` with an email nobody uses. Note the employee id: `____`
- [ ] Keycloak admin console, realm `rkt`: create a user with the **same email**, **Enabled** on, and a password with **Temporary** off.
- [ ] As admin: `call("GET", "/keycloak/verify-users")` and read the result before continuing. The next step updates **every** account: on/off is copied from Keycloak, and missing roles are added.
- [ ] As admin: `call("POST", "/keycloak/sync-users")`. The test email is listed in `createdUsers`.
- [ ] As admin: `call("GET", "/users/employee/EMPLOYEE_ID")`. Note the **user** id, which differs from the employee id: `____`
- [ ] Private window: the test person can log in.

### A2. Deactivate and activate

Keep the test person logged in, with `call` ready in their window.

| Done | Who | Step | Expected |
|---|---|---|---|
| [ ] | Admin | `call("PATCH", "/employees/deactivate/EMPLOYEE_ID")` | 200 |
| [ ] | Test person | `call("GET", "/employees/me")` with the old token | 403, "Your account has been deactivated. Please contact HR." |
| [ ] | Keycloak | Open the test user | **Enabled** is off |
| [ ] | Test person | Log in again in a new private window | Keycloak refuses |
| [ ] | Admin | `call("PATCH", "/employees/activate/EMPLOYEE_ID")` | 200 |
| [ ] | Test person | Log in again | Works |

### A3. Delete the user account

Copy a fresh token for the test person first.

| Done | Who | Step | Expected |
|---|---|---|---|
| [ ] | Admin | `call("DELETE", "/employees/delete/EMPLOYEE_ID")` | 409, "user accounts: 1" |
| [ ] | Admin | `call("DELETE", "/users/delete/USER_ID")` | 204 |
| [ ] | Keycloak | Open the test user | Still there, **Enabled** is off |
| [ ] | Test person | `call("GET", "/employees/me")` with the old token | 403, "Your account is not linked to an employee record..." |
| [ ] | Test person | `call("GET", "/security/me")` with the old token | 403, same message. **200** means the version without the deleted-user fix is running |
| [ ] | Test person | Log in again in a new private window | Keycloak refuses |

**If Keycloak still lets the person in, or a step returns 5xx:** stop, don't remove real people through the app, and turn **Enabled** off in Keycloak by hand. The likely cause is that the backend's Keycloak client may not manage users.

### A4. Clean up

- [ ] Delete the test user in Keycloak **first**. Otherwise the next sync creates their app account again (switched off), and the employee can't be deleted.
- [ ] `call("DELETE", "/employees/delete/EMPLOYEE_ID")` returns 204.

### Before deploying the deleted-user fix

The fix refuses every login without an app account, not only deleted ones. As admin, run `call("GET", "/keycloak/verify-users")` on prod and look at `keycloakAccountsWithoutPmsUserDetails` for people who still need access. Give them an employee with the same email and run the sync.

Until the fix is deployed, a deleted admin's token keeps working on some admin APIs for up to 15 minutes. Until then, deactivate an admin first, wait 15 minutes, then delete.

## Part B: rights per role (dev only)

You need one login each for an employee and a manager in department **A**, and an admin. Also note the id of an employee in another department **B**. Repeat the admin steps with `HR_ADMIN` if you use that role.

Create these as admin, all with `TEST` in the name: a project, its link to department A, a KRA, a KPA, an assignment of the employee to that KPA, and one task. Note their ids.

The "must be refused" deletes use id `999999`, so nothing is lost if a check fails. There, **404 instead of 403 means the role check is broken**.

### B1. Employee

| Done | Step | Expected |
|---|---|---|
| [ ] | `call("PATCH", "/employees/me", { phone: "+919876543210" })` | 200, phone changed |
| [ ] | `call("PATCH", "/project-kpa-tasks/update/TASK_ID", { status: "COMPLETED" })` on the own task | 200 |
| [ ] | `call("PATCH", "/project-kpa-tasks/update/TASK_ID", { taskName: "TEST renamed" })` on the own task | 403 |
| [ ] | `call("GET", "/employees/OTHER_EMPLOYEE_ID")` | 403 |
| [ ] | `call("PATCH", "/employees/update/OTHER_EMPLOYEE_ID", { phone: "+919876543210" })` | 403 |
| [ ] | `call("GET", "/users")` | 403 |
| [ ] | `call("DELETE", "/project-kpa-tasks/delete/999999")` | 403 |

### B2. Manager of department A

| Done | Step | Expected |
|---|---|---|
| [ ] | `call("PATCH", "/employees/update/EMPLOYEE_A_ID", { phone: "+919876543211" })` | 200 |
| [ ] | The same for the employee in department B | 403 |
| [ ] | `call("PATCH", "/employees/update/OWN_ID", { joiningDate: "2020-01-01" })` (a date different from the current one) | 403 |
| [ ] | `call("PATCH", "/project-kpa-tasks/update/TASK_ID", { taskName: "TEST renamed" })` | 200 |
| [ ] | `call("PATCH", "/projects/update/999999", { })` | 403 |
| [ ] | `call("DELETE", "/project-kras/delete/999999")` | 403 |
| [ ] | `call("DELETE", "/employees/delete/999999")` | 403 |

### B3. Admin

Use only the `TEST` records, in this order.

| Done | Step | Expected |
|---|---|---|
| [ ] | `call("DELETE", "/project-kpas/delete/KPA_ID")` | 409, "assigned employees: 1, tasks: 1" |
| [ ] | `call("DELETE", "/project-kpa-tasks/delete/TASK_ID")` | 204 |
| [ ] | `call("PATCH", "/project-kpa-employees/deactivate/ASSIGNMENT_ID")` | 204 |
| [ ] | `call("DELETE", "/project-kpas/delete/KPA_ID")` | 204 |
| [ ] | `call("DELETE", "/project-kras/delete/KRA_ID")` | 204 |
| [ ] | `call("DELETE", "/projects/delete/PROJECT_ID")` | 409, "departments: 1" |
| [ ] | `call("DELETE", "/project-departments/delete/PROJECT_DEPARTMENT_ID")` | 204 |
| [ ] | `call("DELETE", "/projects/delete/PROJECT_ID")` | 204 |
| [ ] | `call("DELETE", "/users/delete/OWN_USER_ID")` | 400, "You cannot delete your own user account" |

Finally, put back the phone numbers you changed.

## Part C: photos

- [ ] As the employee: upload a photo. It shows in the header and the profile.
- [ ] As an admin on **another computer**: open that employee. The same photo shows.
- [ ] As the employee: remove the photo. After a reload the admin sees the initials.

## If something differs

Note the step, the time, the status and the response. If the response has a `traceId`, include it. Never include the token.
