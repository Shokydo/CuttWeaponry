param($classFile, $outputFile)

# Декомпиляция с помощью javap -c -p
$result = javap -c -p -l -verbose $classFile 2>&1

# Записываем результат
$result | Out-File -FilePath $outputFile -Encoding UTF8

Write-Host "Decompiled: $classFile -> $outputFile"
