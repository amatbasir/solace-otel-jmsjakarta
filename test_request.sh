#!/bin/bash

echo "Sending test request..."
curl -v "http://localhost:8081/trigger?message=EndToEndTest_$(date +%s)"
echo -e "\nRequest sent."
