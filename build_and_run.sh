#!/bin/bash

echo "Building the application..."
mvn clean install -DskipTests

if [ $? -ne 0 ]; then
    echo "Build failed."
    exit 1
fi

echo "Starting the application..."
mvn spring-boot:run
