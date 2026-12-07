# API Reference

Base URL: `http://localhost:8081`

All responses use the project envelope:

```json
{
  "success": true,
  "errorMsg": null,
  "data": {},
  "total": null
}
```

For authenticated requests, send the token returned from login in the `authorization` header. Public read endpoints are listed below. Other routes require a logged-in user. Admin routes require a user whose database role is `ADMIN`; missing or insufficient credentials return HTTP 401 or 403.

## Login

| Method | Path | Auth | Parameters |
|---|---|---|---|
| POST | `/api/v1/users/code?phone={phone}` | No | Phone number query parameter |
| POST | `/api/v1/users/login` | No | JSON: `{"phone":"...","code":"..."}` or password form supported by the existing service |
| POST | `/api/v1/users/logout` | Yes | Empty body |
| GET | `/api/v1/users/me` | Yes | Current account |

The local demo code is stored in Redis and printed to the application log. It does not send an SMS.

## Places

| Method | Path | Auth | Parameters |
|---|---|---|---|
| GET | `/api/v1/place-categories/list` | No | None |
| GET | `/api/v1/places/{id}` | No | Place ID |
| GET | `/api/v1/places/of/type?typeId={id}&current=1&x={lng}&y={lat}` | No | Type, page, optional coordinates |
| GET | `/api/v1/places/nearby?categoryId={id}&longitude={lng}&latitude={lat}&current=1` | No | Valid longitude/latitude and page |
| GET | `/api/v1/places/of/name?name={keyword}&current=1` | No | Optional keyword and page |
| POST | `/api/v1/places` | Admin | JSON place fields |
| PUT | `/api/v1/places` | Admin | JSON place fields including `id` |

## Posts and Comments

| Method | Path | Auth | Parameters |
|---|---|---|---|
| GET | `/api/v1/posts/hot?current=1` | No | Page |
| GET | `/api/v1/posts/{id}` | No | Post ID; hidden posts are not returned |
| GET | `/api/v1/posts/likes/{id}` | No | Post ID; newest five like relations |
| GET | `/api/v1/posts/uv/{id}` | No | Post ID; daily approximate UV |
| GET | `/api/v1/posts/of/user?id={userId}&current=1` | No | Public posts by user |
| GET | `/api/v1/posts/of/me?current=1` | Yes | Current user's public posts |
| GET | `/api/v1/posts/of/follow?lasted={millis}&ofset=0` | Yes | Feed cursor; parameter spellings retained for compatibility |
| POST | `/api/v1/posts` | Yes | Create post; select exactly one local `shopId` or AMap `placeId`/`placeProvider` location |
| PUT | `/api/v1/posts/like/{id}` | Yes | Set current user's like state to liked; safe to retry |
| DELETE | `/api/v1/posts/like/{id}` | Yes | Set current user's like state to unliked; safe to retry |
| DELETE | `/api/v1/posts/{id}` | Yes, owner | Soft-delete own post |
| GET | `/api/v1/comments/{postId}?current=1` | No | Public comments, page |
| POST | `/api/v1/comments/{postId}` | Yes | JSON: `{"content":"..."}` |
| DELETE | `/api/v1/comments/item/{commentId}` | Yes, owner | Delete own comment |
| POST | `/api/v1/posts/{postId}/reports` | Yes | JSON: `{"reason":"..."}` |

For a local place, the create-post JSON uses `shopId` for backward compatibility. For a map POI, it uses `placeProvider:"AMAP"`, `placeId`, `placeName`, `placeAddress`, `placeLongitude`, and `placeLatitude`. The server validates coordinates and rejects requests that include both or neither location type.

## Follows

| Method | Path | Auth | Parameters |
|---|---|---|---|
| PUT | `/api/v1/follows/{userId}/{isFollow}` | Yes | `isFollow` is `true` or `false` |
| GET | `/api/v1/follows/or/not/{userId}` | Yes | Follow state |
| GET | `/api/v1/follows/common/{userId}` | Yes | Common follows, calculated from MySQL |

## Upload

| Method | Path | Auth | Parameters |
|---|---|---|---|
| POST | `/upload/blog` | Yes | Multipart field `file`; max 5 MB; JPG/JPEG/PNG/WEBP/GIF |

Uploaded images are served from `/blogs/**`.

## Admin Content

Admin role is assigned out of band after migration, for example:

```sql
UPDATE tb_user SET role = 'ADMIN' WHERE phone = '<admin-phone>';
```

Then log out and log in again so the role is refreshed in the Redis session.

| Method | Path | Auth | Parameters |
|---|---|---|---|
| GET | `/api/v1/admin/content/posts?current=1&status=0` | Admin | `status` optional: `0` public, `2` hidden |
| PUT | `/api/v1/admin/content/posts/{postId}/status` | Admin | JSON: `{"status":0}` or `{"status":2}` |
| GET | `/api/v1/admin/content/reports?current=1` | Admin | Paginated reports |
| PUT | `/api/v1/admin/content/reports/{reportId}/resolve` | Admin | Mark report handled |

Browser-based admin console: `http://localhost:8081/admin.html`. Sign in on the home page first; the same-origin token is reused.

## Compatibility Routes

The previous `/shop`, `/shop-type`, `/blog`, `/follow`, `/blog-comments`, and `/user` routes remain as aliases where the controllers declare them. New work should use `/api/v1`.
