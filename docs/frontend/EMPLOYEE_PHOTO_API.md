# Employee photo API: frontend integration

Employee photos are now stored on the server, so everyone who may see an employee sees the same photo on every device. Use these APIs instead of the photos in `localStorage`.

> **Availability:** branch `feature/employee-photo`. Before using it on production, check that `GET /employees/me` returns `hasPhoto`. If it doesn't, the backend isn't deployed there yet.

| | |
|---|---|
| Production API | `https://api-performance.rishikirti.com` |
| Login | `Authorization: Bearer <Keycloak token>` on every request, also for the image |
| Swagger (dev) | `http://<dev-backend>:8080/swagger-ui.html` |

## 1. New fields on every employee

`EmployeeResponseDto` has two new fields. They are in every response that returns an employee: `GET /employees`, `/employees/{id}`, `/employees/me`, and after create, update, activate and deactivate.

```ts
hasPhoto: boolean;
photoUpdatedAt: string | null;   // e.g. "2026-12-31T18:08:17.136512", null without a photo
```

Treat `photoUpdatedAt` as a version text: compare it and put it in the URL exactly as received. It has no time zone, and converting it with `new Date()` loses digits.

All other fields and APIs are unchanged.

## 2. Endpoints

"Admins" means `ADMIN` and `HR_ADMIN`.

| API | Who | Send | Success |
|---|---|---|---|
| `GET /employees/{employeeId}/photo` | Everyone who may open that employee | - | 200, image bytes |
| `PUT /employees/me/photo` | All, own photo | `FormData` with `file` | 200, employee |
| `DELETE /employees/me/photo` | All, own photo | - | 204, no body |
| `PUT /employees/{employeeId}/photo` | Admins: anyone. Manager: own department | `FormData` with `file` | 200, employee |
| `DELETE /employees/{employeeId}/photo` | Admins: anyone. Manager: own department | - | 204, no body |

- There is no `GET /employees/me/photo`. For your own photo use `GET /employees/{id}/photo` with the `id` from `GET /employees/me`.
- `PUT` replaces the old photo. There is one photo per employee.
- `DELETE` also returns 204 when there is no photo.

### Who sees which photo

| Role | Can see | Can change |
|---|---|---|
| Employee | Own | Own, only through `/me/photo` |
| Manager | Own department | Own, and own department |
| Admins | All | All |

An employee gets 403 on `PUT` and `DELETE /employees/{employeeId}/photo`, even with their own id.

## 3. Show a photo

1. Request it **only when `hasPhoto` is true**. Otherwise show the initials.
2. Add the version: `/employees/12/photo?v=<encodeURIComponent(photoUpdatedAt)>`. The browser keeps the image for a day, and a new version makes it load the new photo.
3. Load it with the shared axios client as a **blob**. A plain `<img src>` can't send the token.

```js
const res = await api.get(`/employees/${employee.id}/photo`, {
  params: { v: employee.photoUpdatedAt },   // axios encodes it
  responseType: "blob",
});
const url = URL.createObjectURL(res.data);  // <img src={url}>
```

Keep one object URL per employee and `photoUpdatedAt`. Call `URL.revokeObjectURL(url)` when the photo is replaced or removed, and on logout. In long lists, load photos only for the rows on screen.

Response headers: `Content-Type: image/jpeg`, `image/png` or `image/webp`, and `Cache-Control: private, max-age=86400`.

## 4. Upload a photo

| Rule | Value |
|---|---|
| Part name | `file` |
| Formats | JPEG, PNG, WebP. Checked from the content, not the file name |
| Size | At most 2 MB (2,097,152 bytes) |

```js
const form = new FormData();
form.append("file", blob, "photo.jpg");
const res = await api.put("/employees/me/photo", form);   // or `/employees/${id}/photo`
const employee = res.data.data;                           // has the new photoUpdatedAt
```

**Check the `Content-Type`.** If the shared axios client sets `application/json` as its default, axios can send the form as JSON and the upload fails with 415. In the browser's Network tab the request must show `multipart/form-data; boundary=...`. Remove the JSON default for this request and never write the `multipart/form-data` header without a boundary.

Response 200:

```json
{
  "success": true,
  "status": 200,
  "message": "Photo updated successfully.",
  "data": {
    "id": 12,
    "employeeCode": 1012,
    "firstName": "Asha",
    "lastName": "Rao",
    "email": "asha.rao@example.com",
    "phone": "+919876543210",
    "joiningDate": "2024-05-01",
    "department": { "id": 3, "departmentCode": 103, "departmentName": "Software Development" },
    "designations": [{ "id": 7, "designationName": "Developer" }],
    "active": true,
    "hasPhoto": true,
    "photoUpdatedAt": "2026-12-31T18:08:17.136512"
  },
  "timestamp": "2026-12-31T18:08:17.201"
}
```

Put `data` into the page state, so the new photo shows at once without a reload.

The server removes GPS location and other hidden data, and stores sideways phone photos (JPEG) upright. The stored image can therefore differ slightly from the uploaded file.

## 5. Remove a photo

```js
await api.delete("/employees/me/photo");   // or `/employees/${id}/photo`
```

There is no body in the response. Set `hasPhoto: false` and `photoUpdatedAt: null` on that employee, revoke its object URL and show the initials.

## 6. Errors

Show `message` as it is. The sentences are written for users.

| Status | `errorCode` | `message` | When |
|---|---|---|---|
| 400 | `VAL-001` | Choose an image file. | No file, or an empty one |
| 400 | `VAL-001` | Only JPG, PNG or WebP images are allowed. | Other or damaged file |
| 400 | `VAL-001` | The image is larger than 2 MB. | Too large |
| 401 | - | Authentication is required to access this resource... | No token, or expired |
| 403 | `AUTH-002` | Managers can only change photos in their own department. | Manager, other department |
| 403 | `AUTH-002` | (general "not allowed" message) | Role or record not allowed |
| 404 | `EMP-001` | Employee not found with id 12. | Unknown employee |
| 404 | `EMP-007` | Employee 12 has no photo. | `GET` without a photo: show the initials |
| 415 | `GEN-001` | Unsupported content type. | The upload was not sent as `multipart/form-data` |

```json
{
  "timestamp": "2026-12-31T18:10:02.114",
  "status": 400,
  "error": "Bad Request",
  "errorCode": "VAL-001",
  "message": "The image is larger than 2 MB.",
  "path": "/employees/me/photo",
  "traceId": "3f0c0d0e-5f0b-4a57-9d0c-0c1c7a0f6c11",
  "validationErrors": { "file": "The image is larger than 2 MB." }
}
```

**Errors of the image request are blobs too**, because of `responseType: "blob"`. Read them like this:

```js
const body = JSON.parse(await error.response.data.text());
```

## 7. Where to use it

| Place | What to do |
|---|---|
| Header and Profile page | Show the own photo. Upload and remove with `/employees/me/photo` |
| Employees page and employee details | Show photos. Offer upload and remove with `/employees/{employeeId}/photo` to Admins, and to managers for their own department (compare `department.id` with the one from `GET /employees/me`) |
| Logged-in user's own row on the Employees page | Use `/employees/me/photo`; it works for every role |

Deactivating an employee keeps the photo. Deleting the employee deletes it.

### Photos already in localStorage

Upload a local photo once, only when `hasPhoto` is false and the logged-in user may change that employee. Remove the local copy only after the server answers 200. If the server already has a photo, show that one and never overwrite it.

## 8. Checklist

- [ ] No photo request is sent when `hasPhoto` is false
- [ ] Photos show on another browser or device after login
- [ ] After an upload or removal, the header, profile and list change without a reload
- [ ] The upload is sent as `multipart/form-data` with a boundary
- [ ] A text file renamed to `.jpg` and a file over 2 MB show the backend's message
- [ ] An employee has no upload button for others; a manager only for their own department
- [ ] Object URLs are revoked on replace, remove and logout
- [ ] Tested as Employee, Manager and Admin
