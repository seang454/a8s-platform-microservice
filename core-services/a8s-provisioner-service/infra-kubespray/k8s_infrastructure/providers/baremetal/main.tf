terraform {
  required_version = ">= 1.6.0"
}

# Universal On-Premise / Bare-Metal / VMware / KVM provider.
# Accepts pre-provisioned hosts in var.provider_config.nodes so any data center
# without a Terraform API can participate in Single or Hybrid Kubernetes clusters.
locals {
  short_id       = substr(lower(replace(var.cluster_id, "/[^a-zA-Z0-9]/", "")), 0, 8)
  cluster_prefix = "a8s-${local.short_id}"
  raw_nodes      = try(var.provider_config.nodes, [])

  control_planes = [
    for idx, n in slice(local.raw_nodes, 0, min(var.control_plane_count, length(local.raw_nodes))) : {
      name          = format("master%02d", var.control_plane_index_offset + idx + 1)
      instance_name = try(n.hostname, format("%s-master%02d", local.cluster_prefix, var.control_plane_index_offset + idx + 1))
      role          = "control_plane"
      cloud         = "baremetal"
      zone          = var.region_code
      machine_type  = var.control_plane_instance_type
      public_ip     = try(n.public_ip, null)
      private_ip    = n.private_ip
      behind_nat    = try(n.behind_nat, true)
      ssh_user      = try(n.ssh_user, var.ssh_user)
    }
  ]

  worker_slice_start = min(var.control_plane_count, length(local.raw_nodes))
  worker_slice_end   = min(local.worker_slice_start + var.worker_count, length(local.raw_nodes))

  workers = [
    for idx, n in slice(local.raw_nodes, local.worker_slice_start, local.worker_slice_end) : {
      name          = format("worker%02d", var.worker_index_offset + idx + 1)
      instance_name = try(n.hostname, format("%s-worker%02d", local.cluster_prefix, var.worker_index_offset + idx + 1))
      role          = "worker"
      cloud         = "baremetal"
      zone          = var.region_code
      machine_type  = var.worker_instance_type
      public_ip     = try(n.public_ip, null)
      private_ip    = n.private_ip
      behind_nat    = try(n.behind_nat, true)
      ssh_user      = try(n.ssh_user, var.ssh_user)
    }
  ]
}
