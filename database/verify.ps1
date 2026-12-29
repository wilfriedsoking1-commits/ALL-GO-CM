# Verification idempotente des migrations et du seed PostgreSQL (A01, A03)
$ErrorActionPreference = "Stop"

$Root = Split-Path -Parent $PSScriptRoot
$EnvFile = Join-Path $Root ".env"
if (Test-Path $EnvFile) {
    Get-Content $EnvFile | ForEach-Object {
        if ($_ -match '^\s*([^#][^=]*)\s*=\s*(.*)\s*$') {
            $name = $matches[1].Trim()
            $val = $matches[2].Trim()
            [Environment]::SetEnvironmentVariable($name, $val, "Process")
        }
    }
}

$DbHost = if ($env:DB_HOST) { $env:DB_HOST } else { "localhost" }
$DbPort = if ($env:DB_PORT) { $env:DB_PORT } else { "5432" }
$DbName = if ($env:DB_NAME) { $env:DB_NAME } else { "allgocm" }
$DbUser = if ($env:DB_USER) { $env:DB_USER } else { "allgocm_app" }
$DbPass = $env:DB_PASSWORD

$Psql = (Get-Command psql -ErrorAction SilentlyContinue).Source
if (-not $Psql) {
    $Psql = "C:\Program Files\PostgreSQL\18\bin\psql.exe"
}
if (-not (Test-Path $Psql)) {
    throw "psql introuvable"
}

if ($DbPass) { $env:PGPASSWORD = $DbPass }

function Invoke-SqlFile([string]$FilePath) {
    & $Psql -h $DbHost -p $DbPort -U $DbUser -d $DbName -v ON_ERROR_STOP=1 -f $FilePath
    if ($LASTEXITCODE -ne 0) { throw "Echec SQL sur $FilePath" }
}

$Migrations = Get-ChildItem (Join-Path $PSScriptRoot "migrations\*.sql") | Sort-Object Name
$Seed = Join-Path $PSScriptRoot "seed\seed_demo.sql"

Write-Host "==> Passe 1 : migrations + seed"
foreach ($m in $Migrations) { Invoke-SqlFile $m.FullName }
Invoke-SqlFile $Seed

Write-Host "==> Passe 2 : verification d'idempotence"
foreach ($m in $Migrations) { Invoke-SqlFile $m.FullName }
Invoke-SqlFile $Seed

$CheckSql = @'
DO $$
DECLARE
    c_villes INT;
    c_ent INT;
    c_ag INT;
    c_traj INT;
    c_dep INT;
    c_tar INT;
    c_users INT;
    c_res INT;
    c_neg INT;
    c_one INT;
BEGIN
    SELECT COUNT(*) INTO c_villes FROM ville;
    SELECT COUNT(*) INTO c_ent FROM entreprise_transport;
    SELECT COUNT(*) INTO c_ag FROM agence;
    SELECT COUNT(*) INTO c_traj FROM trajet;
    SELECT COUNT(*) INTO c_dep FROM depart_programme;
    SELECT COUNT(*) INTO c_tar FROM tarif;
    SELECT COUNT(*) INTO c_users FROM users;
    SELECT COUNT(*) INTO c_res FROM reservation;
    SELECT COUNT(*) INTO c_neg FROM depart_programme WHERE places_dispo < 0;
    SELECT COUNT(*) INTO c_one FROM depart_programme WHERE places_dispo = 1;

    IF c_villes < 5 THEN RAISE EXCEPTION 'villes < 5: %', c_villes; END IF;
    IF c_ent < 3 THEN RAISE EXCEPTION 'entreprises < 3: %', c_ent; END IF;
    IF c_ag < 6 THEN RAISE EXCEPTION 'agences < 6: %', c_ag; END IF;
    IF c_traj < 8 THEN RAISE EXCEPTION 'trajets < 8: %', c_traj; END IF;
    IF c_dep < 24 THEN RAISE EXCEPTION 'departs < 24: %', c_dep; END IF;
    IF c_tar < 12 THEN RAISE EXCEPTION 'tarifs < 12: %', c_tar; END IF;
    IF c_users < 10 THEN RAISE EXCEPTION 'users < 10: %', c_users; END IF;
    IF c_res < 5 THEN RAISE EXCEPTION 'reservations < 5: %', c_res; END IF;
    IF c_neg <> 0 THEN RAISE EXCEPTION 'places_dispo negatives: %', c_neg; END IF;
    IF c_one < 1 THEN RAISE EXCEPTION 'aucun depart avec places_dispo = 1'; END IF;
END $$;
SELECT 'PASS database verification: ' ||
       (SELECT COUNT(*) FROM ville) || ' villes, ' ||
       (SELECT COUNT(*) FROM entreprise_transport) || ' entreprises, ' ||
       (SELECT COUNT(*) FROM agence) || ' agences, ' ||
       (SELECT COUNT(*) FROM trajet) || ' trajets, ' ||
       (SELECT COUNT(*) FROM depart_programme) || ' departs, ' ||
       (SELECT COUNT(*) FROM tarif) || ' tarifs, ' ||
       (SELECT COUNT(*) FROM users) || ' users, ' ||
       (SELECT COUNT(*) FROM reservation) || ' reservations' AS summary;
'@

$CheckSql | & $Psql -h $DbHost -p $DbPort -U $DbUser -d $DbName -v ON_ERROR_STOP=1 -t -A
if ($LASTEXITCODE -ne 0) { throw "Echec des assertions BDD" }
