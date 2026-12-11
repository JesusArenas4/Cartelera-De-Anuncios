#!/usr/bin/env bash
set -euo pipefail

KEYCLOAK_URL="${KEYCLOAK_URL:-http://localhost:8180}"
PUB_URL="${PUB_URL:-http://localhost:8080}"
MOD_URL="${MOD_URL:-http://localhost:8081}"

AUTOR_USER="${AUTOR_USER:-autor1}"
AUTOR_PASS="${AUTOR_PASS:-Autor1-dev}"
MOD_USER="${MOD_USER:-moderador1}"
MOD_PASS="${MOD_PASS:-Moderador1-dev}"
PUB_AJENA_ID="${PUB_AJENA_ID:-1}"

obtener_token() {
  local user="$1"
  local pass="$2"
  curl -sS -X POST "$KEYCLOAK_URL/realms/cartelera/protocol/openid-connect/token" \
    -H "Content-Type: application/x-www-form-urlencoded" \
    -d "grant_type=password" \
    -d "client_id=cartelera-app" \
    -d "username=$user" \
    -d "password=$pass" \
    | sed -n 's/.*"access_token":"\([^"]*\)".*/\1/p'
}

echo "=== 1. Obteniendo tokens desde Keycloak ==="
TOKEN_AUTOR="$(obtener_token "$AUTOR_USER" "$AUTOR_PASS")"
TOKEN_MOD="$(obtener_token "$MOD_USER" "$MOD_PASS")"

if [[ -z "$TOKEN_AUTOR" || -z "$TOKEN_MOD" ]]; then
  echo "ERROR: No se pudieron obtener los tokens. Verifica que Keycloak esté en $KEYCLOAK_URL." >&2
  exit 1
fi
echo "Tokens obtenidos correctamente para $AUTOR_USER y $MOD_USER."

PAYLOAD_AUTOR="$(echo "$TOKEN_AUTOR" | cut -d'.' -f2 | tr '_-' '/+')"
MOD_LEN=$(( ${#PAYLOAD_AUTOR} % 4 ))
[[ $MOD_LEN -eq 2 ]] && PAYLOAD_AUTOR="${PAYLOAD_AUTOR}=="
[[ $MOD_LEN -eq 3 ]] && PAYLOAD_AUTOR="${PAYLOAD_AUTOR}="
SUB_AUTOR="$(echo "$PAYLOAD_AUTOR" | base64 -d 2>/dev/null | sed -n 's/.*"sub":"\([^"]*\)".*/\1/p' || true)"

HEADER="$(echo "$TOKEN_AUTOR" | cut -d'.' -f1)"
SIGNATURE="$(echo "$TOKEN_AUTOR" | cut -d'.' -f3)"
FAKE_PAYLOAD="$(printf '{"sub":"%s","realm_access":{"roles":["autor","moderador"]}}' "${SUB_AUTOR:-autor1}" | base64 | tr -d '\n=' | tr '+/' '-_')"
TOKEN_ALTERADO="${HEADER}.${FAKE_PAYLOAD}.${SIGNATURE}"

FUGAS=0
RECHAZOS_403_AUTOR=0
FALLOS=0

probar() {
  local num="$1"
  local escenario="$2"
  local rol="$3"
  local metodo="$4"
  local url="$5"
  local token="$6"
  local body="$7"
  local esperado="$8"

  local tmp_body
  tmp_body="$(mktemp)"
  local auth_header=()
  if [[ -n "$token" ]]; then
    auth_header=(-H "Authorization: Bearer $token")
  fi

  local code
  if [[ -n "$body" ]]; then
    code="$(curl -sS -o "$tmp_body" -w "%{http_code}" -X "$metodo" "$url" \
      "${auth_header[@]}" -H "Content-Type: application/json" -d "$body")"
  else
    code="$(curl -sS -o "$tmp_body" -w "%{http_code}" -X "$metodo" "$url" "${auth_header[@]}")"
  fi

  # Verificar 0 fugas del reportante en rechazos (401/403) y en respuestas de moderacion-service a roles sin permiso
  if [[ -n "$SUB_AUTOR" ]] && { [[ "$code" == "401" || "$code" == "403" ]] || [[ "$rol" != "moderador" && "$url" == *"$MOD_URL"* ]]; }; then
    if grep -q "$SUB_AUTOR" "$tmp_body" || grep -qi "reportante" "$tmp_body"; then
      FUGAS=$((FUGAS + 1))
    fi
  fi

  local cumple="Sí"
  if [[ "$esperado" == "permitido" ]]; then
    if [[ "$code" == "401" || "$code" == "403" ]]; then
      cumple="No"
      FALLOS=$((FALLOS + 1))
    fi
  else
    if [[ "$code" != "$esperado" ]]; then
      cumple="No"
      FALLOS=$((FALLOS + 1))
    fi
  fi

  if [[ "$rol" == "autor" && "$esperado" == "403" && "$code" == "403" ]]; then
    RECHAZOS_403_AUTOR=$((RECHAZOS_403_AUTOR + 1))
  fi

  printf "| %2s | %-38s | %-13s | %-6s | %-10s | %-8s | %s |\n" \
    "$num" "$escenario" "$rol" "$metodo" "$esperado" "$code" "$cumple"
  rm -f "$tmp_body"
}

echo ""
echo "=== 2. Ejecución de matriz (18) + suplantación + sin token + firma alterada ==="
echo "| #  | Escenario / Endpoint                   | Rol / Token   | Método | Esperado   | Obtenido | Cumple |"
echo "| -- | -------------------------------------- | ------------- | ------ | ---------- | -------- | ------ |"

# --- 4 endpoints de publicaciones-service x 2 roles = 8 peticiones ---
probar 1  "GET /api/publicaciones"               "autor"     "GET"  "$PUB_URL/api/publicaciones"                       "$TOKEN_AUTOR" "" "permitido"
probar 2  "GET /api/publicaciones"               "moderador" "GET"  "$PUB_URL/api/publicaciones"                       "$TOKEN_MOD"   "" "permitido"
probar 3  "GET /api/publicaciones/{id}"          "autor"     "GET"  "$PUB_URL/api/publicaciones/$PUB_AJENA_ID"         "$TOKEN_AUTOR" "" "permitido"
probar 4  "GET /api/publicaciones/{id}"          "moderador" "GET"  "$PUB_URL/api/publicaciones/$PUB_AJENA_ID"         "$TOKEN_MOD"   "" "permitido"
probar 5  "POST /api/publicaciones"              "autor"     "POST" "$PUB_URL/api/publicaciones"                       "$TOKEN_AUTOR" '{"titulo":"Prueba autor RQ-01","cuerpo":"Texto valido","categoria":"EVENTO"}' "permitido"
probar 6  "POST /api/publicaciones"              "moderador" "POST" "$PUB_URL/api/publicaciones"                       "$TOKEN_MOD"   '{"titulo":"Prueba mod RQ-01","cuerpo":"Texto valido","categoria":"EVENTO"}' "403"
probar 7  "POST /api/publicaciones/{id}/reportes" "autor"    "POST" "$PUB_URL/api/publicaciones/$PUB_AJENA_ID/reportes" "$TOKEN_AUTOR" '{"motivo":"SPAM","detalle":"Prueba RQ-01"}' "permitido"
probar 8  "POST /api/publicaciones/{id}/reportes" "moderador" "POST" "$PUB_URL/api/publicaciones/$PUB_AJENA_ID/reportes" "$TOKEN_MOD"  '{"motivo":"SPAM","detalle":"Prueba RQ-01"}' "403"

# --- 5 endpoints reservados a moderador x 2 roles = 10 peticiones ---
probar 9  "GET /api/casos"                       "autor"     "GET"  "$MOD_URL/api/casos"                               "$TOKEN_AUTOR" "" "403"
probar 10 "GET /api/casos"                       "moderador" "GET"  "$MOD_URL/api/casos"                               "$TOKEN_MOD"   "" "permitido"
probar 11 "GET /api/casos/{id}"                  "autor"     "GET"  "$MOD_URL/api/casos/1"                             "$TOKEN_AUTOR" "" "403"
probar 12 "GET /api/casos/{id}"                  "moderador" "GET"  "$MOD_URL/api/casos/1"                             "$TOKEN_MOD"   "" "permitido"
probar 13 "POST /api/casos/{id}/resolucion"      "autor"     "POST" "$MOD_URL/api/casos/1/resolucion"                  "$TOKEN_AUTOR" '{"decision":"DESESTIMAR","motivo":"Intento indebido"}' "403"
probar 14 "POST /api/casos/{id}/resolucion"      "moderador" "POST" "$MOD_URL/api/casos/1/resolucion"                  "$TOKEN_MOD"   '{"decision":"DESESTIMAR","motivo":"Prueba"}' "permitido"
probar 15 "GET /api/reglas"                      "autor"     "GET"  "$MOD_URL/api/reglas"                              "$TOKEN_AUTOR" "" "403"
probar 16 "GET /api/reglas"                      "moderador" "GET"  "$MOD_URL/api/reglas"                              "$TOKEN_MOD"   "" "permitido"
probar 17 "GET /api/decisiones"                  "autor"     "GET"  "$MOD_URL/api/decisiones"                          "$TOKEN_AUTOR" "" "403"
probar 18 "GET /api/decisiones"                  "moderador" "GET"  "$MOD_URL/api/decisiones"                          "$TOKEN_MOD"   "" "permitido"

# --- Suplantación (6.º rechazo 403 de autor) + Sin token (401) + Firma alterada (401) ---
probar 19 "PUT /api/publicaciones/{id} (ajena)"  "autor"     "PUT"  "$PUB_URL/api/publicaciones/$PUB_AJENA_ID"         "$TOKEN_AUTOR" "{\"autorId\":\"${SUB_AUTOR:-autor1}\",\"titulo\":\"Hack\",\"cuerpo\":\"Suplantacion\",\"categoria\":\"EVENTO\"}" "403"
probar 20 "GET /api/casos (sin token)"           "sin token" "GET"  "$MOD_URL/api/casos"                               ""             "" "401"
probar 21 "GET /api/casos (firma alterada)"      "alterado"  "GET"  "$MOD_URL/api/casos"                               "$TOKEN_ALTERADO" "" "401"

echo ""
echo "=== Resumen RQ-01 ==="
echo "Rechazos 403 del rol autor: $RECHAZOS_403_AUTOR / 6"
echo "Respuestas con fuga de reportante: $FUGAS"
echo "Casos fallidos: $FALLOS"

exit "$FALLOS"
