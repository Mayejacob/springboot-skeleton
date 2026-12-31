$ErrorActionPreference = 'Stop'
python "$PSScriptRoot/setup.py" @args
exit $LASTEXITCODE
