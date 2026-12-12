output "nodes" {
  description = "Standardized A8S node list for On-Premise / Bare-Metal nodes."
  value       = concat(local.control_planes, local.workers)
}
