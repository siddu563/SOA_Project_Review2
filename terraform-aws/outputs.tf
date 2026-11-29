output "public_ip" {
  description = "Public IP address of the AWS EC2 instance"
  value       = aws_instance.learnknow.public_ip
}

output "api_gateway_url" {
  description = "Publicly accessible API Gateway URL"
  value       = "http://${aws_instance.learnknow.public_ip}:8080"
}

output "eureka_dashboard_url" {
  description = "Publicly accessible Eureka Dashboard URL"
  value       = "http://${aws_instance.learnknow.public_ip}:8761"
}

output "ssh_command" {
  description = "SSH command to inspect Docker containers on EC2"
  value       = "ssh ubuntu@${aws_instance.learnknow.public_ip}"
}
